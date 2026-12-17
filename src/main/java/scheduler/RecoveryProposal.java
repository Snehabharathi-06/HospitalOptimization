package scheduler;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** An OFFER of an alternative slot. It is not a booking until the patient accepts it. */
public class RecoveryProposal {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final Doctor doctor;
    private final LocalDateTime start;
    private final LocalDateTime end;
    private final boolean sameDoctor;

    public RecoveryProposal(Doctor doctor, LocalDateTime start, LocalDateTime end, boolean sameDoctor) {
        this.doctor = doctor;
        this.start = start;
        this.end = end;
        this.sameDoctor = sameDoctor;
    }

    public Doctor getDoctor() { return doctor; }
    public LocalDateTime getStart() { return start; }
    public LocalDateTime getEnd() { return end; }
    public boolean isSameDoctor() { return sameDoctor; }

    @Override
    public String toString() {
        return doctor.getName() + " " + start.format(TIME) + "-" + end.format(TIME)
                + (sameDoctor ? " (same doctor)" : " (different doctor)");
    }
}
