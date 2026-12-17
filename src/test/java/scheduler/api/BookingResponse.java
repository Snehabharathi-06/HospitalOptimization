package scheduler.api;

import scheduler.persistence.AppointmentEntity;
import scheduler.persistence.BookingEntity;
import scheduler.persistence.DoctorEntity;

/**
 * JSON view of one confirmed booking. It copies plain values out of the database rows, so no JPA entity
 * (and none of its lazy-loading internals) is ever sent to a client.
 * Field names match the preview response (ScheduleResultResponse) wherever they mean the same thing.
 * Times are plain text such as "2026-10-13T10:00".
 */
public record BookingResponse(
        int id,                  // the booking's own ID
        int appointmentId,       // which appointment request this booking confirms
        int patientId,
        String priority,         // EMERGENCY, URGENT or ROUTINE
        String specialization,   // what the patient asked for
        int durationMinutes,
        String requestedTime,    // when the patient asked to be seen
        int doctorId,
        String doctorName,
        String start,            // confirmed start
        String end,              // confirmed end
        boolean moved) {         // true if the confirmed start differs from the requested time

    /**
     * The booking must have been loaded together with its doctor and appointment
     * (BookingRepository.findAllWithDetails / findByIdWithDetails), and this must be called inside a transaction.
     */
    public static BookingResponse from(BookingEntity booking) {
        AppointmentEntity appointment = booking.getAppointment();
        DoctorEntity doctor = booking.getDoctor();
        return new BookingResponse(
                booking.getId(),
                appointment.getId(),
                appointment.getPatientId(),
                appointment.getPriority().name(),
                appointment.getSpecialization(),
                appointment.getDurationMinutes(),
                appointment.getRequestedTime().toString(),
                doctor.getId(),
                doctor.getName(),
                booking.getStartTime().toString(),
                booking.getEndTime().toString(),
                !booking.getStartTime().equals(appointment.getRequestedTime()));
    }
}