package scheduler.api;

import scheduler.Appointment;
import scheduler.ScheduleResult;

/** JSON-friendly view of one ScheduleResult (the engine class itself exposes too many internals). */
public record ScheduleResultResponse(
        int appointmentId,
        int patientId,
        String priority,
        String specialization,
        String status,          // BOOKED or NOT_BOOKED
        Integer doctorId,       // null when not booked
        String doctorName,      // null when not booked
        String requestedTime,
        String start,           // null when not booked
        String end,             // null when not booked
        boolean moved,          // true if booked at a different time than requested
        String message) {

    public static ScheduleResultResponse from(ScheduleResult r) {
        Appointment a = r.getAppointment();
        boolean booked = r.isScheduled();
        return new ScheduleResultResponse(
                a.getAppointmentId(),
                a.getPatientId(),
                a.getPriority().name(),
                a.getSpecialization(),
                booked ? "BOOKED" : "NOT_BOOKED",
                booked ? r.getDoctor().getDoctorId() : null,
                booked ? r.getDoctor().getName() : null,
                a.getRequestedTime().toString(),
                booked ? r.getStart().toString() : null,
                booked ? r.getStart().plusMinutes(a.getDurationMinutes()).toString() : null,
                booked && !r.getStart().equals(a.getRequestedTime()),
                r.getMessage());
    }
}
