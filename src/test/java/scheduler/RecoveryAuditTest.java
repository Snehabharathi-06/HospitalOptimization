package scheduler;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Audit tests: boundary cases, competition, release of held slots and repeated answers. */
class RecoveryAuditTest {

    private static final LocalDate DAY = LocalDate.of(2026, 10, 13);

    private SchedulingService scheduling;
    private RecoveryService recovery;

    @BeforeEach
    void setUp() {
        scheduling = new SchedulingService();
        recovery = new RecoveryService(scheduling);
    }

    // ---------- helpers ----------

    private LocalDateTime at(int hour, int minute) {
        return DAY.atTime(hour, minute);
    }

    private Doctor doctor(int id, String name, LocalTime from, LocalTime to, boolean onLeave) {
        return new Doctor(id, name, "Cardiology", from, to, onLeave);
    }

    private Doctor doctor(int id, String name, int fromHour, int toHour) {
        return doctor(id, name, LocalTime.of(fromHour, 0), LocalTime.of(toHour, 0), false);
    }

    private Appointment appt(int id, Priority p, int waiting, LocalDateTime requested, int minutes) {
        return new Appointment(id, 100 + id, "Cardiology", requested, minutes, p, waiting);
    }

    private ScheduleResult book(Appointment a, Doctor d) {
        ScheduleResult r = scheduling.schedule(List.of(a), List.of(d)).get(0);
        assertTrue(r.isScheduled(), "test setup: appointment should have been booked");
        return r;
    }

    /** Bookings never overlap each other or an unavailable period, and stay inside working hours. */
    private void assertConflictFree(Doctor d) {
        List<TimeSlot> slots = d.getBookedSlots();
        for (int i = 0; i < slots.size(); i++) {
            TimeSlot a = slots.get(i);
            assertFalse(a.getStart().toLocalTime().isBefore(d.getWorkStart()), "starts before work hours");
            assertFalse(a.getEnd().toLocalTime().isAfter(d.getWorkEnd()), "ends after work hours");
            for (TimeSlot off : d.getUnavailablePeriods()) {
                assertFalse(off.overlaps(a.getStart(), a.getEnd()), "booked inside an unavailable period");
            }
            for (int j = i + 1; j < slots.size(); j++) {
                TimeSlot b = slots.get(j);
                assertFalse(a.overlaps(b.getStart(), b.getEnd()), "two bookings overlap");
            }
        }
    }

    // ---------- 1. unavailability ending exactly at the proposed slot's start ----------

    @Test
    void unavailabilityEndingExactlyAtSlotStart_slotIsOfferedAtThatMoment() {
        Doctor rao = doctor(1, "Dr. Rao", 9, 13);
        book(appt(1, Priority.ROUTINE, 0, at(10, 0), 30), rao);

        RecoveryCase c = recovery.handleDoctorUnavailable(
                rao, at(10, 0), at(11, 0), List.of(rao), Set.of()).get(0);

        assertEquals(RecoveryStatus.PROPOSED, c.getStatus());
        assertEquals(at(11, 0), c.getProposal().getStart());   // period end == slot start is allowed
        assertFalse(scheduling.isDoctorAvailable(rao, at(10, 45), at(11, 15)));  // a slot that starts before the period ends is not
    }

    @Test
    void unavailabilityEndingOffTheQuarterHourGrid_proposesExactEndTime() {
        Doctor rao = doctor(1, "Dr. Rao", 9, 13);
        book(appt(1, Priority.ROUTINE, 0, at(10, 0), 30), rao);

        RecoveryCase c = recovery.handleDoctorUnavailable(
                rao, at(10, 0), at(11, 10), List.of(rao), Set.of()).get(0);

        assertEquals(at(11, 10), c.getProposal().getStart());   // not 11:15
    }

    @Test
    void earliestSlotIsFoundRightAfterAShortBooking() {
        Doctor mehta = doctor(1, "Dr. Mehta", 9, 12);
        book(appt(1, Priority.ROUTINE, 0, at(9, 0), 20), mehta);          // 09:00-09:20

        ScheduleResult r = book(appt(2, Priority.ROUTINE, 0, at(9, 0), 30), mehta);

        assertEquals(at(9, 20), r.getStart());                              // not 09:30
    }

    // ---------- 2. overlapping bookings and unavailable periods ----------

    @Test
    void newRequestsAreNeverBookedInsideUnavailablePeriodOrOnTopOfEachOther() {
        Doctor rao = doctor(1, "Dr. Rao", 9, 13);
        rao.markUnavailable(at(10, 0), at(11, 0));

        List<ScheduleResult> results = scheduling.schedule(List.of(
                appt(1, Priority.ROUTINE, 0, at(10, 15), 30),
                appt(2, Priority.ROUTINE, 0, at(10, 15), 30)), List.of(rao));

        assertTrue(results.get(0).isScheduled());
        assertTrue(results.get(1).isScheduled());
        assertEquals(at(11, 0), results.get(0).getStart());
        assertEquals(at(11, 30), results.get(1).getStart());
        assertConflictFree(rao);
    }

    @Test
    void proposalIsInvalidatedWhenDoctorBecomesUnavailableAgain() {
        Doctor rao = doctor(1, "Dr. Rao", 9, 13);
        book(appt(1, Priority.ROUTINE, 0, at(10, 0), 30), rao);
        RecoveryCase c = recovery.handleDoctorUnavailable(
                rao, at(10, 0), at(11, 0), List.of(rao), Set.of()).get(0);
        assertEquals(at(11, 0), c.getProposal().getStart());

        rao.markUnavailable(at(11, 0), at(12, 0));      // new absence covers the held slot
        recovery.acceptProposal(c);

        assertEquals(RecoveryStatus.UNRESOLVED, c.getStatus());
        assertTrue(rao.getBookedSlots().isEmpty());
        assertTrue(rao.getHeldSlots().isEmpty());
        assertConflictFree(rao);
    }

    // ---------- 3. competition for the same slot ----------

    @Test
    void twoEqualPriorityAppointmentsCompeteForOneSlot_onlyOneIsProposed() {
        Doctor rao = doctor(1, "Dr. Rao", LocalTime.of(9, 0), LocalTime.of(11, 30), false);
        book(appt(1, Priority.ROUTINE, 30, at(10, 0), 30), rao);
        book(appt(2, Priority.ROUTINE, 90, at(10, 30), 30), rao);

        List<RecoveryCase> cases = recovery.handleDoctorUnavailable(
                rao, at(10, 0), at(11, 0), List.of(rao), Set.of());

        // only the 11:00-11:30 slot remains; longer waiting time wins the tie within the same priority
        assertEquals(2, cases.get(0).getAppointment().getAppointmentId());
        assertEquals(RecoveryStatus.PROPOSED, cases.get(0).getStatus());
        assertEquals(RecoveryStatus.UNRESOLVED, cases.get(1).getStatus());
        assertEquals(1, rao.getHeldSlots().size());     // the slot is held once, never twice
    }

    @Test
    void emergencyBeatsRoutineNoMatterHowLongTheRoutinePatientWaited() {
        Doctor rao = doctor(1, "Dr. Rao", LocalTime.of(9, 0), LocalTime.of(11, 30), false);
        book(appt(1, Priority.ROUTINE, 10_000, at(10, 0), 30), rao);
        book(appt(2, Priority.EMERGENCY, 0, at(10, 30), 30), rao);

        List<RecoveryCase> cases = recovery.handleDoctorUnavailable(
                rao, at(10, 0), at(11, 0), List.of(rao), Set.of());

        assertEquals(2, cases.get(0).getAppointment().getAppointmentId());
        assertEquals(RecoveryStatus.PROPOSED, cases.get(0).getStatus());
        assertEquals(RecoveryStatus.UNRESOLVED, cases.get(1).getStatus());
    }

    @Test
    void waitingTimeAloneNeverLiftsRoutineOverUrgentInTheQueue() {
        PriorityQueue<Appointment> q = scheduling.buildQueue(List.of(
                appt(1, Priority.ROUTINE, 100_000, at(9, 0), 30),
                appt(2, Priority.URGENT, 0, at(9, 0), 30)));

        assertEquals(2, q.poll().getAppointmentId());
    }

    // ---------- 4. rejection releases the held slot ----------

    @Test
    void rejectedProposalReleasesSlotSoAnotherRequestCanUseIt() {
        Doctor rao = doctor(1, "Dr. Rao", 9, 13);
        book(appt(1, Priority.ROUTINE, 0, at(10, 0), 30), rao);
        RecoveryCase c = recovery.handleDoctorUnavailable(
                rao, at(10, 0), at(11, 0), List.of(rao), Set.of()).get(0);
        assertEquals(at(11, 0), c.getProposal().getStart());
        assertEquals(1, rao.getHeldSlots().size());

        recovery.rejectProposal(c);

        assertTrue(rao.getHeldSlots().isEmpty());
        ScheduleResult other = book(appt(2, Priority.ROUTINE, 0, at(11, 0), 30), rao);
        assertEquals(at(11, 0), other.getStart());      // the released slot is really free again
        assertConflictFree(rao);
    }

    // ---------- 5. repeated accept / reject attempts ----------

    @Test
    void secondAnswerAfterAcceptIsRefusedAndNothingIsBookedTwice() {
        Doctor rao = doctor(1, "Dr. Rao", 9, 13);
        book(appt(1, Priority.ROUTINE, 0, at(10, 0), 30), rao);
        RecoveryCase c = recovery.handleDoctorUnavailable(
                rao, at(10, 0), at(11, 0), List.of(rao), Set.of()).get(0);
        recovery.acceptProposal(c);

        assertThrows(IllegalStateException.class, () -> recovery.acceptProposal(c));
        assertThrows(IllegalStateException.class, () -> recovery.rejectProposal(c));

        assertEquals(RecoveryStatus.ACCEPTED, c.getStatus());
        assertEquals(1, rao.getBookedSlots().size());
        assertTrue(rao.getHeldSlots().isEmpty());
    }

    @Test
    void secondAnswerAfterRejectIsRefusedAndNothingIsBooked() {
        Doctor rao = doctor(1, "Dr. Rao", 9, 13);
        book(appt(1, Priority.ROUTINE, 0, at(10, 0), 30), rao);
        RecoveryCase c = recovery.handleDoctorUnavailable(
                rao, at(10, 0), at(11, 0), List.of(rao), Set.of()).get(0);
        recovery.rejectProposal(c);

        assertThrows(IllegalStateException.class, () -> recovery.rejectProposal(c));
        assertThrows(IllegalStateException.class, () -> recovery.acceptProposal(c));

        assertEquals(RecoveryStatus.REJECTED, c.getStatus());
        assertTrue(rao.getBookedSlots().isEmpty());
        assertTrue(rao.getHeldSlots().isEmpty());
    }

    // ---------- 6. no suitable replacement slot ----------

    @Test
    void appointmentLongerThanRemainingTimeIsUnresolved() {
        Doctor rao = doctor(1, "Dr. Rao", LocalTime.of(9, 0), LocalTime.of(11, 30), false);
        book(appt(1, Priority.URGENT, 0, at(10, 0), 60), rao);

        // only 11:00-11:30 is left, but 60 minutes are needed
        RecoveryCase c = recovery.handleDoctorUnavailable(
                rao, at(10, 0), at(11, 0), List.of(rao), Set.of(1)).get(0);

        assertEquals(RecoveryStatus.UNRESOLVED, c.getStatus());
        assertNull(c.getProposal());
        assertTrue(c.getReason().contains("no free slot"));
        assertTrue(rao.getHeldSlots().isEmpty());
    }

    @Test
    void consentingPatientStillUnresolvedWhenOtherDoctorIsOnLeave() {
        Doctor rao = doctor(1, "Dr. Rao", 9, 13);
        Doctor shah = doctor(2, "Dr. Shah", LocalTime.of(9, 0), LocalTime.of(13, 0), true);
        book(appt(1, Priority.ROUTINE, 0, at(10, 0), 30), rao);

        RecoveryCase c = recovery.handleDoctorUnavailable(
                rao, at(10, 0), at(13, 0), List.of(rao, shah), Set.of(1)).get(0);

        assertEquals(RecoveryStatus.UNRESOLVED, c.getStatus());
        assertTrue(shah.getHeldSlots().isEmpty());
        assertTrue(shah.getBookedSlots().isEmpty());
    }
}
