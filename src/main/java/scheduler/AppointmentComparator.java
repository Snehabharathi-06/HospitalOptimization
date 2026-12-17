package scheduler;

import java.util.Comparator;

/**
 * Decides who comes FIRST in the PriorityQueue.
 * compare() returns a negative number if 'a' should come before 'b'.
 *
 * Rules, checked in this order:
 *   1. Higher priority level first            (EMERGENCY > URGENT > ROUTINE)
 *   2. Longer waiting time first
 *   3. Earlier requested time first
 *   4. Smaller appointment ID first           (only so the order is always predictable)
 */
public class AppointmentComparator implements Comparator<Appointment> {

    @Override
    public int compare(Appointment a, Appointment b) {
        // b first, then a  => bigger value comes first (descending)
        int result = Integer.compare(b.getPriority().getLevel(), a.getPriority().getLevel());
        if (result != 0) return result;

        result = Integer.compare(b.getWaitingMinutes(), a.getWaitingMinutes());
        if (result != 0) return result;

        // a first, then b  => smaller value comes first (ascending)
        result = a.getRequestedTime().compareTo(b.getRequestedTime());
        if (result != 0) return result;

        return Integer.compare(a.getAppointmentId(), b.getAppointmentId());
    }
}
