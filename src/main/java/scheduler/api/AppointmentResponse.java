package scheduler.api;

import scheduler.persistence.AppointmentEntity;

/** JSON view of a stored appointment request. */
public record AppointmentResponse(int id, int patientId, String specialization, String requestedTime,
                                  int durationMinutes, String priority, int waitingMinutes) {

    public static AppointmentResponse from(AppointmentEntity e) {
        return new AppointmentResponse(
                e.getId(), e.getPatientId(), e.getSpecialization(), e.getRequestedTime().toString(),
                e.getDurationMinutes(), e.getPriority().name(), e.getWaitingMinutes());
    }
}
