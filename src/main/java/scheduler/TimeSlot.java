package scheduler;

import java.time.LocalDateTime;

/**
 * A block of time for a doctor. It is used for booked slots, held (proposed) slots
 * and unavailable periods. A slot may remember which Appointment it belongs to.
 */
public class TimeSlot {
    private final LocalDateTime start;
    private final LocalDateTime end;
    private final Appointment appointment;   // null for unavailable periods / old-style slots

    public TimeSlot(LocalDateTime start, LocalDateTime end) {
        this(start, end, null);
    }

    public TimeSlot(LocalDateTime start, LocalDateTime end, Appointment appointment) {
        this.start = start;
        this.end = end;
        this.appointment = appointment;
    }

    public LocalDateTime getStart() { return start; }
    public LocalDateTime getEnd() { return end; }
    public Appointment getAppointment() { return appointment; }

    /** True if [otherStart, otherEnd) shares any time with this slot. Touching ends do not overlap. */
    public boolean overlaps(LocalDateTime otherStart, LocalDateTime otherEnd) {
        return otherStart.isBefore(end) && otherEnd.isAfter(start);
    }
}
