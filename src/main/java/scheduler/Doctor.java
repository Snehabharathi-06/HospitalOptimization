package scheduler;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** A doctor with daily working hours, a leave flag, and the slots already booked. */
public class Doctor {
    private final int doctorId;
    private final String name;
    private final String specialization;
    private final LocalTime workStart;
    private final LocalTime workEnd;
    private boolean onLeave;
    private final List<TimeSlot> bookedSlots = new ArrayList<>();          // confirmed appointments
    private final List<TimeSlot> heldSlots = new ArrayList<>();            // reserved for pending proposals
    private final List<TimeSlot> unavailablePeriods = new ArrayList<>();   // e.g. sudden absence 10:00-12:00

    public Doctor(int doctorId, String name, String specialization,
                  LocalTime workStart, LocalTime workEnd, boolean onLeave) {
        this.doctorId = doctorId;
        this.name = name;
        this.specialization = specialization;
        this.workStart = workStart;
        this.workEnd = workEnd;
        this.onLeave = onLeave;
    }

    public void addBooking(LocalDateTime start, LocalDateTime end) {
        bookedSlots.add(new TimeSlot(start, end));
    }

    /** Confirmed booking that remembers its appointment (needed for recovery). */
    public void addBooking(LocalDateTime start, LocalDateTime end, Appointment appointment) {
        bookedSlots.add(new TimeSlot(start, end, appointment));
    }

    public void cancelBooking(TimeSlot slot) {
        bookedSlots.remove(slot);
    }

    /** Reserve a slot for a proposal so no other request can take it while the patient decides. */
    public void holdSlot(LocalDateTime start, LocalDateTime end, Appointment appointment) {
        heldSlots.add(new TimeSlot(start, end, appointment));
    }

    public void releaseHold(Appointment appointment) {
        heldSlots.removeIf(s -> s.getAppointment() != null
                && s.getAppointment().getAppointmentId() == appointment.getAppointmentId());
    }

    /** Mark the doctor unavailable between 'from' and 'to' (does not touch existing bookings). */
    public void markUnavailable(LocalDateTime from, LocalDateTime to) {
        if (!from.isBefore(to)) {
            throw new IllegalArgumentException("'from' must be before 'to'");
        }
        unavailablePeriods.add(new TimeSlot(from, to));
    }

    public int getDoctorId() { return doctorId; }
    public String getName() { return name; }
    public String getSpecialization() { return specialization; }
    public LocalTime getWorkStart() { return workStart; }
    public LocalTime getWorkEnd() { return workEnd; }
    public boolean isOnLeave() { return onLeave; }
    public void setOnLeave(boolean onLeave) { this.onLeave = onLeave; }
    public List<TimeSlot> getBookedSlots() { return bookedSlots; }
    public List<TimeSlot> getHeldSlots() { return heldSlots; }
    public List<TimeSlot> getUnavailablePeriods() { return unavailablePeriods; }
}
