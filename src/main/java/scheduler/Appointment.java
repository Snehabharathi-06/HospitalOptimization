package scheduler;

import java.time.LocalDateTime;

/** One appointment REQUEST. It only holds data; it contains no scheduling logic. */
public class Appointment {
    private final int appointmentId;
    private final int patientId;
    private final String specialization;
    private final LocalDateTime requestedTime;
    private final int durationMinutes;
    private final Priority priority;
    private final int waitingMinutes;

    public Appointment(int appointmentId, int patientId, String specialization,
                       LocalDateTime requestedTime, int durationMinutes,
                       Priority priority, int waitingMinutes) {
        this.appointmentId = appointmentId;
        this.patientId = patientId;
        this.specialization = specialization;
        this.requestedTime = requestedTime;
        this.durationMinutes = durationMinutes;
        this.priority = priority;
        this.waitingMinutes = waitingMinutes;
    }

    public int getAppointmentId() { return appointmentId; }
    public int getPatientId() { return patientId; }
    public String getSpecialization() { return specialization; }
    public LocalDateTime getRequestedTime() { return requestedTime; }
    public int getDurationMinutes() { return durationMinutes; }
    public Priority getPriority() { return priority; }
    public int getWaitingMinutes() { return waitingMinutes; }

    @Override
    public String toString() {
        return "Appt#" + appointmentId + " (patient " + patientId + ", "
                + specialization + ", " + priority + ", waited " + waitingMinutes + " min)";
    }
}
