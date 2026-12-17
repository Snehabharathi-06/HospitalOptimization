package scheduler;
 
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;
 
/**
 * Handles a doctor becoming unavailable: finds the affected appointments, searches for
 * alternative slots (in priority order), and lets patients accept or reject the offers.
 * It reuses SchedulingService for all availability / overlap checks.
 */
public class RecoveryService {
    private final SchedulingService scheduling;
 
    public RecoveryService(SchedulingService scheduling) {
        this.scheduling = scheduling;
    }
 
    /** Confirmed bookings of this doctor that share time with [from, to). Changes nothing. */
    public List<TimeSlot> findAffectedBookings(Doctor doctor, LocalDateTime from, LocalDateTime to) {
        List<TimeSlot> affected = new ArrayList<>();
        for (TimeSlot slot : doctor.getBookedSlots()) {
            if (slot.getAppointment() != null && slot.overlaps(from, to)) {
                affected.add(slot);
            }
        }
        return affected;
    }
 
    /**
     * Main entry point.
     * @param consentingAppointmentIds IDs of appointments whose patients explicitly agreed
     *                                 to see a different doctor (in the real app this comes from the patient)
     * @return one RecoveryCase per affected appointment, in the order they were processed
     */
    public List<RecoveryCase> handleDoctorUnavailable(Doctor doctor, LocalDateTime from, LocalDateTime to,
                                                      List<Doctor> allDoctors,
                                                      Set<Integer> consentingAppointmentIds) {
        doctor.markUnavailable(from, to);
 
        // Priority order reuses the existing comparator.
        AppointmentComparator comparator = new AppointmentComparator();
        PriorityQueue<RecoveryCase> queue =
                new PriorityQueue<>((x, y) -> comparator.compare(x.getAppointment(), y.getAppointment()));
 
        for (TimeSlot slot : findAffectedBookings(doctor, from, to)) {
            queue.add(new RecoveryCase(slot.getAppointment(), doctor, slot.getStart(), slot.getEnd()));
            doctor.cancelBooking(slot);   // the original is recorded in the case, the slot is freed
        }
 
        List<RecoveryCase> processed = new ArrayList<>();
        while (!queue.isEmpty()) {
            RecoveryCase next = queue.poll();   // most urgent affected appointment first
            boolean consent = consentingAppointmentIds.contains(next.getAppointment().getAppointmentId());
            findAlternative(next, allDoctors, consent);
            processed.add(next);
        }
        return processed;
    }
 
    /** Patient accepts: the held slot becomes a confirmed booking (after a safety re-check). */
    public void acceptProposal(RecoveryCase c) {
        requireProposed(c);
        RecoveryProposal p = c.getProposal();
        Doctor d = p.getDoctor();
 
        d.releaseHold(c.getAppointment());
        if (scheduling.isDoctorAvailable(d, p.getStart(), p.getEnd())
                && !scheduling.hasOverlap(d, p.getStart(), p.getEnd())) {
            d.addBooking(p.getStart(), p.getEnd(), c.getAppointment());
            c.markAccepted();
        } else {
            c.markUnresolved("proposed slot is no longer available");
        }
    }
 
    /** Patient rejects: the held slot is released for others. Nothing is booked. */
    public void rejectProposal(RecoveryCase c) {
        requireProposed(c);
        c.getProposal().getDoctor().releaseHold(c.getAppointment());
        c.markRejected();
    }
 
    // ---------- private helpers ----------
 
    private void findAlternative(RecoveryCase c, List<Doctor> allDoctors, boolean consent) {
        Appointment a = c.getAppointment();
        Doctor original = c.getOriginalDoctor();
        LocalDateTime from = c.getOriginalStart();
 
        // Step 1: same doctor
        LocalDateTime start = scheduling.findEarliestSlot(original, a, from);
        if (start != null) {
            propose(c, original, start, true);
            return;
        }
 
        // Step 2: another doctor, only with explicit consent
        if (!consent) {
            c.markUnresolved("no free slot with " + original.getName()
                    + " that day; patient has not agreed to another doctor");
            return;
        }
 
        Doctor bestDoctor = null;
        LocalDateTime bestStart = null;
        for (Doctor d : allDoctors) {
            if (d.getDoctorId() == original.getDoctorId()) continue;
            if (!d.getSpecialization().equalsIgnoreCase(a.getSpecialization())) continue;
 
            LocalDateTime s = scheduling.findEarliestSlot(d, a, from);
            if (s != null && (bestStart == null || s.isBefore(bestStart))) {
                bestDoctor = d;
                bestStart = s;
            }
        }
 
        if (bestDoctor == null) {
            c.markUnresolved("no free slot that day with " + original.getName()
                    + " or any other " + a.getSpecialization() + " doctor");
        } else {
            propose(c, bestDoctor, bestStart, false);
        }
    }
 
    private void propose(RecoveryCase c, Doctor doctor, LocalDateTime start, boolean sameDoctor) {
        LocalDateTime end = start.plusMinutes(c.getAppointment().getDurationMinutes());
        doctor.holdSlot(start, end, c.getAppointment());   // reserve it, but do NOT confirm it
        c.markProposed(new RecoveryProposal(doctor, start, end, sameDoctor));
    }
 
    private void requireProposed(RecoveryCase c) {
        if (c.getStatus() != RecoveryStatus.PROPOSED) {
            throw new IllegalStateException("Only a PROPOSED case can be answered, but status is " + c.getStatus());
        }
    }
}