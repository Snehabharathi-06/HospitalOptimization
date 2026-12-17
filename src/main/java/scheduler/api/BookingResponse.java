package scheduler.api;

import scheduler.persistence.AppointmentEntity;
import scheduler.persistence.BookingEntity;
import scheduler.persistence.DoctorEntity;

public record BookingResponse(
        int id,
        int appointmentId,
        int patientId,
        String priority,
        String specialization,
        int durationMinutes,
        String requestedTime,
        int doctorId,
        String doctorName,
        String start,
        String end,
        boolean moved) {

    public static BookingResponse from(BookingEntity b) {
        AppointmentEntity a = b.getAppointment();
        DoctorEntity d = b.getDoctor();
        return new BookingResponse(
                b.getId(),
                a.getId(),
                a.getPatientId(),
                a.getPriority().name(),
                a.getSpecialization(),
                a.getDurationMinutes(),
                a.getRequestedTime().toString(),
                d.getId(),
                d.getName(),
                b.getStartTime().toString(),
                b.getEndTime().toString(),
                !b.getStartTime().equals(a.getRequestedTime()));
    }
}
