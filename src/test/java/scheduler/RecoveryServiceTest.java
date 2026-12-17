package scheduler;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RecoveryServiceTest {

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

    private Doctor cardiologist(int id, String name, int fromHour, int toHour) {
        return new Doctor(id, name, "Cardiology", LocalTime.of(fromHour, 0), LocalTime.of(toHour, 0), false);
    }

    private Appointment appt(int id, Priority p, LocalDateTime requested) {
        return new Appointment(id, 100 + id, "Cardiology", requested, 30, p, 10);
    }

    /** Books through the real scheduler so the appointment is genuinely confirmed. */
    private void book(List<Appointment> appointments, List<Doctor> doctors) {
        for (ScheduleResult r : scheduling.schedule(appointments, doctors)) {
            assertTrue(r.isScheduled(), "test setup: appointment should have been booked");
        }
    }

    /** No two bookings overlap, all are inside working hours, none touch an unavailable period. */
    private void assertConflictFree(Doctor d) {
        List<TimeSlot> slots = d.getBookedSlots();
        for (int i = 0; i < slots.size(); i++) {
            TimeSlot a = slots.get(i);
            assertFalse(a.getStart().toLocalTime().isBefore(d.getWorkStart()), "starts before work hours");
            assertFalse(a.getEnd().toLocalTime().isAfter(d.getWorkEnd()), "ends after work hours");
            for (TimeSlot off : d.getUnavailablePeriods()) {
                assertFalse(off.overlaps(a.getStart(), a.getEnd()), "booked inside unavailable period");
            }
            for (int j = i + 1; j < slots.size(); j++) {
                TimeSlot b = slots.get(j);
                assertFalse(a.overlaps(b.getStart(), b.getEnd()), "two bookings overlap");
            }
        }
    }

    // ---------- doctor unavailability and detection ----------

    @Test
    void unavailablePeriodBlocksDoctor() {
        Doctor rao = cardiologist(1, "Dr. Rao", 9, 13);
        rao.markUnavailable(at(10, 0), at(11, 0));

        assertFalse(scheduling.isDoctorAvailable(rao, at(10, 30), at(11, 0)));
        assertTrue(scheduling.isDoctorAvailable(rao, at(9, 30), at(10, 0)));   // ends exactly when period starts
        assertTrue(scheduling.isDoctorAvailable(rao, at(11, 0), at(11, 30)));  // starts exactly when period ends
    }

    @Test
    void invalidUnavailablePeriodIsRejected() {
        Doctor rao = cardiologist(1, "Dr. Rao", 9, 13);
        assertThrows(IllegalArgumentException.class, () -> rao.markUnavailable(at(11, 0), at(10, 0)));
    }

    @Test
    void onlyOverlappingConfirmedAppointmentsAreAffected() {
        Doctor rao = cardiologist(1, "Dr. Rao", 9, 13);
        Appointment before = appt(1, Priority.ROUTINE, at(9, 30));   // 09:30-10:00 touches start only
        Appointment inside = appt(2, Priority.ROUTINE, at(10, 30));  // 10:30-11:00 affected
        Appointment after = appt(3, Priority.ROUTINE, at(11, 0));    // 11:00-11:30 touches end only
        book(List.of(before, inside, after), List.of(rao));

        List<TimeSlot> affected = recovery.findAffectedBookings(rao, at(10, 0), at(11, 0));

        assertEquals(1, affected.size());
        assertEquals(2, affected.get(0).getAppointment().getAppointmentId());
    }

    // ---------- required scenarios ----------

    @Test
    void sameDoctorAvailableLaterThatDay_proposesLaterSlot() {
        Doctor rao = cardiologist(1, "Dr. Rao", 9, 13);
        Appointment a = appt(1, Priority.ROUTINE, at(10, 0));
        book(List.of(a), List.of(rao));

        List<RecoveryCase> cases = recovery.handleDoctorUnavailable(
                rao, at(10, 0), at(11, 0), List.of(rao), Set.of());

        assertEquals(1, cases.size());
        RecoveryCase c = cases.get(0);
        assertEquals(RecoveryStatus.PROPOSED, c.getStatus());
        assertSame(rao, c.getProposal().getDoctor());
        assertTrue(c.getProposal().isSameDoctor());
        assertEquals(at(11, 0), c.getProposal().getStart());
        assertEquals(at(11, 30), c.getProposal().getEnd());

        // original details are preserved
        assertSame(a, c.getAppointment());
        assertSame(rao, c.getOriginalDoctor());
        assertEquals(at(10, 0), c.getOriginalStart());
        assertEquals(at(10, 30), c.getOriginalEnd());

        // proposal is only held, NOT confirmed
        assertTrue(rao.getBookedSlots().isEmpty());
        assertEquals(1, rao.getHeldSlots().size());
    }

    @Test
    void sameDoctorUnavailable_anotherDoctorProposedWhenPatientConsents() {
        Doctor rao = cardiologist(1, "Dr. Rao", 9, 13);
        Doctor shah = cardiologist(2, "Dr. Shah", 9, 13);
        Appointment a = appt(1, Priority.ROUTINE, at(10, 0));
        book(List.of(a), List.of(rao, shah));
        assertEquals(1, rao.getBookedSlots().size());   // setup: booked with Dr. Rao

        List<RecoveryCase> cases = recovery.handleDoctorUnavailable(
                rao, at(10, 0), at(13, 0), List.of(rao, shah), Set.of(1));

        RecoveryCase c = cases.get(0);
        assertEquals(RecoveryStatus.PROPOSED, c.getStatus());
        assertSame(shah, c.getProposal().getDoctor());
        assertFalse(c.getProposal().isSameDoctor());
        assertEquals(at(10, 0), c.getProposal().getStart());
        assertTrue(shah.getBookedSlots().isEmpty());   // proposed, not booked
    }

    @Test
    void patientDoesNotConsentToAnotherDoctor_caseIsUnresolved() {
        Doctor rao = cardiologist(1, "Dr. Rao", 9, 13);
        Doctor shah = cardiologist(2, "Dr. Shah", 9, 13);
        book(List.of(appt(1, Priority.ROUTINE, at(10, 0))), List.of(rao, shah));

        List<RecoveryCase> cases = recovery.handleDoctorUnavailable(
                rao, at(10, 0), at(13, 0), List.of(rao, shah), Set.of());

        RecoveryCase c = cases.get(0);
        assertEquals(RecoveryStatus.UNRESOLVED, c.getStatus());
        assertNull(c.getProposal());
        assertTrue(c.getReason().contains("not agreed"));
        assertTrue(shah.getBookedSlots().isEmpty());
        assertTrue(shah.getHeldSlots().isEmpty());   // Dr. Shah was never even considered
    }

    @Test
    void patientRejectsProposal_outcomeRecordedAndSlotReleased() {
        Doctor rao = cardiologist(1, "Dr. Rao", 9, 13);
        book(List.of(appt(1, Priority.ROUTINE, at(10, 0))), List.of(rao));
        RecoveryCase c = recovery.handleDoctorUnavailable(
                rao, at(10, 0), at(11, 0), List.of(rao), Set.of()).get(0);

        recovery.rejectProposal(c);

        assertEquals(RecoveryStatus.REJECTED, c.getStatus());
        assertNotNull(c.getProposal());                 // the offer is kept as a record
        assertTrue(rao.getHeldSlots().isEmpty());       // slot released for others
        assertTrue(rao.getBookedSlots().isEmpty());     // nothing was booked
        assertThrows(IllegalStateException.class, () -> recovery.acceptProposal(c)); // cannot answer twice
    }

    @Test
    void patientAcceptsProposal_becomesConfirmedBooking() {
        Doctor rao = cardiologist(1, "Dr. Rao", 9, 13);
        Appointment a = appt(1, Priority.ROUTINE, at(10, 0));
        book(List.of(a), List.of(rao));
        RecoveryCase c = recovery.handleDoctorUnavailable(
                rao, at(10, 0), at(11, 0), List.of(rao), Set.of()).get(0);

        recovery.acceptProposal(c);

        assertEquals(RecoveryStatus.ACCEPTED, c.getStatus());
        assertEquals(1, rao.getBookedSlots().size());
        assertSame(a, rao.getBookedSlots().get(0).getAppointment());
        assertEquals(at(11, 0), rao.getBookedSlots().get(0).getStart());
        assertTrue(rao.getHeldSlots().isEmpty());
        assertEquals(at(10, 0), c.getOriginalStart());  // original still preserved
    }

    @Test
    void noSuitableSlot_caseIsUnresolvedWithReason() {
        Doctor rao = cardiologist(1, "Dr. Rao", 9, 13);
        book(List.of(appt(1, Priority.ROUTINE, at(12, 30))), List.of(rao));   // 12:30-13:00, last slot of the day

        // patient consents, but there is no other Cardiology doctor and Dr. Rao's day ends at 13:00
        RecoveryCase c = recovery.handleDoctorUnavailable(
                rao, at(12, 0), at(13, 0), List.of(rao), Set.of(1)).get(0);

        assertEquals(RecoveryStatus.UNRESOLVED, c.getStatus());
        assertNull(c.getProposal());
        assertTrue(c.getReason().contains("no free slot"));
        assertTrue(rao.getBookedSlots().isEmpty());
        assertTrue(rao.getHeldSlots().isEmpty());
    }

    @Test
    void competingAppointments_processedInPriorityOrder() {
        // Dr. Rao works 09:00-11:30; after the 10:00-11:00 absence only ONE 30-minute slot (11:00-11:30) remains.
        Doctor raoDay = new Doctor(1, "Dr. Rao", "Cardiology", LocalTime.of(9, 0), LocalTime.of(11, 30), false);
        Appointment routine = appt(1, Priority.ROUTINE, at(10, 0));     // earlier in the day
        Appointment emergency = appt(2, Priority.EMERGENCY, at(10, 30)); // later in the day, but more urgent
        book(List.of(routine, emergency), List.of(raoDay));

        List<RecoveryCase> cases = recovery.handleDoctorUnavailable(
                raoDay, at(10, 0), at(11, 0), List.of(raoDay), Set.of());

        assertEquals(2, cases.size());
        // processed in priority order, not in time order
        assertEquals(2, cases.get(0).getAppointment().getAppointmentId());
        assertEquals(RecoveryStatus.PROPOSED, cases.get(0).getStatus());
        assertEquals(at(11, 0), cases.get(0).getProposal().getStart());
        // the routine request loses the only slot
        assertEquals(1, cases.get(1).getAppointment().getAppointmentId());
        assertEquals(RecoveryStatus.UNRESOLVED, cases.get(1).getStatus());
    }

    @Test
    void existingAppointmentsRemainConflictFreeAfterRecovery() {
        Doctor rao = cardiologist(1, "Dr. Rao", 9, 13);
        Appointment affected = appt(1, Priority.ROUTINE, at(10, 0));    // 10:00-10:30
        Appointment unaffected = appt(2, Priority.ROUTINE, at(11, 0));  // 11:00-11:30 already taken
        book(List.of(affected, unaffected), List.of(rao));

        RecoveryCase c = recovery.handleDoctorUnavailable(
                rao, at(10, 0), at(11, 0), List.of(rao), Set.of()).get(0);

        // 11:00 is occupied by the unaffected appointment, so the proposal must skip to 11:30
        assertEquals(at(11, 30), c.getProposal().getStart());

        recovery.acceptProposal(c);

        assertEquals(2, rao.getBookedSlots().size());
        assertTrue(rao.getBookedSlots().stream().anyMatch(s -> s.getAppointment() == unaffected
                && s.getStart().equals(at(11, 0))));        // untouched
        assertTrue(rao.getHeldSlots().isEmpty());
        assertConflictFree(rao);
    }
}
