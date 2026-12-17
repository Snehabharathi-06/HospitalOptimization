package scheduler;

import java.time.LocalTime;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.PriorityQueue;

/**
 * The scheduling logic. Works in two separate stages:
 *   Stage 1 - ORDER the requests (PriorityQueue + comparator): who is served first?
 *   Stage 2 - ASSIGN a real slot (doctor + start time) to each request, in that order.
 */
public class SchedulingService {

    /** If the requested time is taken, we try the next time after this many minutes. */
    private static final int SEARCH_STEP_MINUTES = 15;

    // ---------- Stage 1: ordering ----------

    /** A request is eligible if it has the basic data needed to be scheduled. */
    public boolean isEligible(Appointment a) {
        return a != null
                && a.getRequestedTime() != null
                && a.getPriority() != null
                && a.getSpecialization() != null
                && !a.getSpecialization().isBlank()
                && a.getDurationMinutes() > 0;
    }

    /** Puts only the eligible requests into a PriorityQueue ordered by our comparator. */
    public PriorityQueue<Appointment> buildQueue(List<Appointment> requests) {
        PriorityQueue<Appointment> queue = new PriorityQueue<>(new AppointmentComparator());
        for (Appointment a : requests) {
            if (isEligible(a)) {
                queue.add(a);
            }
        }
        return queue;
    }

    // ---------- Validation (two separate checks) ----------

    /** Check 1: is the doctor working (not on leave, inside working hours, not in an unavailable period)? */
    public boolean isDoctorAvailable(Doctor doctor, LocalDateTime start, LocalDateTime end) {
        if (doctor.isOnLeave()) return false;
        boolean overnight = doctor.getWorkStart().isAfter(doctor.getWorkEnd());
        if (!overnight) {
            if (!start.toLocalDate().equals(end.toLocalDate())) return false;
            if (start.toLocalTime().isBefore(doctor.getWorkStart())
                    || end.toLocalTime().isAfter(doctor.getWorkEnd())) {
                return false;
            }
        } else {
            LocalTime sTime = start.toLocalTime();
            LocalTime eTime = end.toLocalTime();
            boolean startOk = !sTime.isBefore(doctor.getWorkStart()) || sTime.isBefore(doctor.getWorkEnd());
            boolean endOk = !eTime.isAfter(doctor.getWorkEnd()) || eTime.isAfter(doctor.getWorkStart());
            boolean spansMidnight = !start.toLocalDate().equals(end.toLocalDate());
            if (spansMidnight) {
                if (start.toLocalDate().plusDays(1).equals(end.toLocalDate())) {
                    if (sTime.isBefore(doctor.getWorkStart()) || eTime.isAfter(doctor.getWorkEnd())) return false;
                } else {
                    return false;
                }
            } else if (!startOk || !endOk) {
                return false;
            }
        }
        for (TimeSlot off : doctor.getUnavailablePeriods()) {
            if (off.overlaps(start, end)) return false;
        }
        return true;
    }

    /**
     * Check 2: does [start, end) clash with a booked slot OR a slot held for a pending proposal?
     * Two time ranges overlap when each one starts before the other one ends.
     * Back-to-back slots (10:00-10:30 and 10:30-11:00) do NOT overlap.
     */
    public boolean hasOverlap(Doctor doctor, LocalDateTime start, LocalDateTime end) {
        for (TimeSlot booked : doctor.getBookedSlots()) {
            if (booked.overlaps(start, end)) return true;
        }
        for (TimeSlot held : doctor.getHeldSlots()) {
            if (held.overlaps(start, end)) return true;
        }
        return false;
    }

    // ---------- Stage 2: slot assignment ----------

    /** Runs the whole process and returns one result per request. */
    public List<ScheduleResult> schedule(List<Appointment> requests, List<Doctor> doctors) {
        List<ScheduleResult> results = new ArrayList<>();

        for (Appointment a : requests) {
            if (!isEligible(a)) {
                results.add(ScheduleResult.unscheduled(a, "invalid request data"));
            }
        }

        PriorityQueue<Appointment> queue = buildQueue(requests);
        while (!queue.isEmpty()) {
            Appointment next = queue.poll();   // always the most urgent one left
            results.add(assignSlot(next, doctors));
        }
        return results;
    }

    /** Finds the earliest free slot among all doctors of the right specialization. */
    private ScheduleResult assignSlot(Appointment a, List<Doctor> doctors) {
        Doctor bestDoctor = null;
        LocalDateTime bestStart = null;
        boolean specializationExists = false;

        for (Doctor d : doctors) {
            if (!d.getSpecialization().equalsIgnoreCase(a.getSpecialization())) continue;
            specializationExists = true;

            LocalDateTime start = findEarliestSlot(d, a, a.getRequestedTime());
            if (start != null && (bestStart == null || start.isBefore(bestStart))) {
                bestDoctor = d;
                bestStart = start;
            }
        }

        if (bestDoctor == null) {
            String reason = specializationExists
                    ? "no free slot with an available " + a.getSpecialization() + " doctor that day"
                    : "no doctor for " + a.getSpecialization();
            return ScheduleResult.unscheduled(a, reason);
        }

        bestDoctor.addBooking(bestStart, bestStart.plusMinutes(a.getDurationMinutes()), a);
        return ScheduleResult.scheduled(a, bestDoctor, bestStart);
    }

    /**
     * Tries 'from' first, then jumps to the next moment something blocking the doctor ends
     * (a booking, a held slot, an unavailable period, or the start of working hours).
     * Returns the earliest start time that is available and overlap-free, or null if none.
     */
    public LocalDateTime findEarliestSlot(Doctor doctor, Appointment a, LocalDateTime from) {
        LocalDateTime start = from;
        boolean overnight = doctor.getWorkStart().isAfter(doctor.getWorkEnd());
        LocalDateTime endOfWorkDay = (!overnight || start.toLocalTime().isBefore(doctor.getWorkEnd()))
                ? start.toLocalDate().atTime(doctor.getWorkEnd())
                : start.toLocalDate().plusDays(1).atTime(doctor.getWorkEnd());

        while (!start.plusMinutes(a.getDurationMinutes()).isAfter(endOfWorkDay)) {
            LocalDateTime end = start.plusMinutes(a.getDurationMinutes());
            if (isDoctorAvailable(doctor, start, end) && !hasOverlap(doctor, start, end)) {
                return start;
            }
            start = nextCandidateStart(doctor, start);
        }
        return null;
    }

    /**
     * The earliest time after 'start' where a new slot could possibly fit: when working hours begin,
     * or when a booking / held slot / unavailable period ends. If nothing ends later, move on by one step.
     * Jumping to these moments (instead of a fixed grid) never skips a feasible start time.
     */
    private LocalDateTime nextCandidateStart(Doctor doctor, LocalDateTime start) {
        LocalDateTime best = null;

        LocalDateTime workStart = start.toLocalDate().atTime(doctor.getWorkStart());
        if (workStart.isAfter(start)) {
            best = workStart;
        }
        for (TimeSlot slot : doctor.getBookedSlots()) best = earlier(best, slot.getEnd(), start);
        for (TimeSlot slot : doctor.getHeldSlots()) best = earlier(best, slot.getEnd(), start);
        for (TimeSlot slot : doctor.getUnavailablePeriods()) best = earlier(best, slot.getEnd(), start);

        return best != null ? best : start.plusMinutes(SEARCH_STEP_MINUTES);
    }

    /** Returns the earlier of 'best' and 'candidate', but only considers candidates after 'start'. */
    private LocalDateTime earlier(LocalDateTime best, LocalDateTime candidate, LocalDateTime start) {
        if (!candidate.isAfter(start)) return best;
        return (best == null || candidate.isBefore(best)) ? candidate : best;
    }
}
