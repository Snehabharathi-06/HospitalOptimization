package scheduler;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.PriorityQueue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SchedulingServiceTest {

    private static final LocalDate DAY = LocalDate.of(2026, 10, 13);
    private SchedulingService service;
    private Doctor cardiologist;

    @BeforeEach
    void setUp() {
        service = new SchedulingService();
        cardiologist = new Doctor(1, "Dr. Rao", "Cardiology",
                LocalTime.of(9, 0), LocalTime.of(13, 0), false);
    }

    private Appointment appt(int id, Priority p, int waiting, LocalDateTime requested) {
        return new Appointment(id, 100 + id, "Cardiology", requested, 30, p, waiting);
    }

    // ----- priority ordering -----

    @Test
    void higherPriorityComesFirst() {
        PriorityQueue<Appointment> q = service.buildQueue(List.of(
                appt(1, Priority.ROUTINE, 500, DAY.atTime(9, 0)),
                appt(2, Priority.EMERGENCY, 0, DAY.atTime(9, 0)),
                appt(3, Priority.URGENT, 100, DAY.atTime(9, 0))));

        assertEquals(2, q.poll().getAppointmentId()); // emergency, even with 0 waiting
        assertEquals(3, q.poll().getAppointmentId()); // urgent
        assertEquals(1, q.poll().getAppointmentId()); // routine
    }

    @Test
    void waitingTimeBreaksPriorityTie() {
        PriorityQueue<Appointment> q = service.buildQueue(List.of(
                appt(1, Priority.URGENT, 30, DAY.atTime(9, 0)),
                appt(2, Priority.URGENT, 90, DAY.atTime(10, 0))));

        assertEquals(2, q.poll().getAppointmentId());
    }

    @Test
    void requestedTimeBreaksPriorityAndWaitingTie() {
        PriorityQueue<Appointment> q = service.buildQueue(List.of(
                appt(1, Priority.URGENT, 60, DAY.atTime(11, 0)),
                appt(2, Priority.URGENT, 60, DAY.atTime(9, 30))));

        assertEquals(2, q.poll().getAppointmentId());
    }

    @Test
    void invalidRequestsAreNotQueued() {
        Appointment bad = new Appointment(9, 109, "Cardiology", DAY.atTime(9, 0), 0, Priority.URGENT, 10);
        assertTrue(service.buildQueue(List.of(bad)).isEmpty());
    }

    // ----- unavailable doctors -----

    @Test
    void doctorOnLeaveIsUnavailable() {
        cardiologist.setOnLeave(true);
        assertFalse(service.isDoctorAvailable(cardiologist, DAY.atTime(10, 0), DAY.atTime(10, 30)));
    }

    @Test
    void doctorOutsideWorkingHoursIsUnavailable() {
        assertFalse(service.isDoctorAvailable(cardiologist, DAY.atTime(8, 30), DAY.atTime(9, 0)));
        assertFalse(service.isDoctorAvailable(cardiologist, DAY.atTime(12, 45), DAY.atTime(13, 15)));
    }

    @Test
    void doctorInsideWorkingHoursIsAvailable() {
        assertTrue(service.isDoctorAvailable(cardiologist, DAY.atTime(10, 0), DAY.atTime(10, 30)));
    }

    @Test
    void requestForDoctorOnLeaveIsNotScheduled() {
        cardiologist.setOnLeave(true);
        List<ScheduleResult> results = service.schedule(
                List.of(appt(1, Priority.EMERGENCY, 0, DAY.atTime(10, 0))), List.of(cardiologist));

        assertFalse(results.get(0).isScheduled());
    }

    // ----- overlapping appointments -----

    @Test
    void overlappingSlotIsDetected() {
        cardiologist.addBooking(DAY.atTime(10, 0), DAY.atTime(10, 30));
        assertTrue(service.hasOverlap(cardiologist, DAY.atTime(10, 15), DAY.atTime(10, 45)));
    }

    @Test
    void backToBackSlotsDoNotOverlap() {
        cardiologist.addBooking(DAY.atTime(10, 0), DAY.atTime(10, 30));
        assertFalse(service.hasOverlap(cardiologist, DAY.atTime(10, 30), DAY.atTime(11, 0)));
    }

    @Test
    void clashingRequestIsMovedToNextFreeSlot() {
        List<ScheduleResult> results = service.schedule(List.of(
                appt(1, Priority.ROUTINE, 100, DAY.atTime(10, 0)),
                appt(2, Priority.EMERGENCY, 0, DAY.atTime(10, 0))), List.of(cardiologist));

        // Emergency is processed first and gets the requested 10:00
        assertEquals(2, results.get(0).getAppointment().getAppointmentId());
        assertEquals(DAY.atTime(10, 0), results.get(0).getStart());
        // Routine wanted 10:00 too, so it is moved to 10:30
        assertEquals(DAY.atTime(10, 30), results.get(1).getStart());
    }
}
