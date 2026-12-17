package scheduler;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** The outcome for one appointment: either booked (doctor + start time) or not booked (reason). */
public class ScheduleResult {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final Appointment appointment;
    private final Doctor doctor;          // null if not scheduled
    private final LocalDateTime start;    // null if not scheduled
    private final String message;

    private ScheduleResult(Appointment appointment, Doctor doctor, LocalDateTime start, String message) {
        this.appointment = appointment;
        this.doctor = doctor;
        this.start = start;
        this.message = message;
    }

    public static ScheduleResult scheduled(Appointment a, Doctor d, LocalDateTime start) {
        return new ScheduleResult(a, d, start, "BOOKED");
    }

    public static ScheduleResult unscheduled(Appointment a, String reason) {
        return new ScheduleResult(a, null, null, "NOT BOOKED - " + reason);
    }

    public boolean isScheduled() { return doctor != null; }
    public Appointment getAppointment() { return appointment; }
    public Doctor getDoctor() { return doctor; }
    public LocalDateTime getStart() { return start; }
    public String getMessage() { return message; }

    @Override
    public String toString() {
        if (!isScheduled()) {
            return appointment + " -> " + message;
        }
        LocalDateTime end = start.plusMinutes(appointment.getDurationMinutes());
        String moved = start.equals(appointment.getRequestedTime())
                ? "" : " (requested " + appointment.getRequestedTime().format(TIME) + ", moved)";
        return appointment + " -> " + doctor.getName() + " "
                + start.format(TIME) + "-" + end.format(TIME) + moved;
    }
}
