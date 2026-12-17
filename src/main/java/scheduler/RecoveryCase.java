package scheduler;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * The full record of ONE affected appointment: what it originally was, what was proposed,
 * and how it ended. The original details are final and never overwritten.
 * Only RecoveryService (same package) can change the status.
 */
public class RecoveryCase {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    // original details (preserved)
    private final Appointment appointment;
    private final Doctor originalDoctor;
    private final LocalDateTime originalStart;
    private final LocalDateTime originalEnd;

    // recovery details (change over time)
    private RecoveryStatus status = RecoveryStatus.PENDING;
    private RecoveryProposal proposal;   // kept even after accept/reject, as a record
    private String reason;

    public RecoveryCase(Appointment appointment, Doctor originalDoctor,
                        LocalDateTime originalStart, LocalDateTime originalEnd) {
        this.appointment = appointment;
        this.originalDoctor = originalDoctor;
        this.originalStart = originalStart;
        this.originalEnd = originalEnd;
    }

    void markProposed(RecoveryProposal p) {
        this.proposal = p;
        this.status = RecoveryStatus.PROPOSED;
        this.reason = "waiting for patient response";
    }

    void markAccepted() {
        this.status = RecoveryStatus.ACCEPTED;
        this.reason = "patient accepted the proposal";
    }

    void markRejected() {
        this.status = RecoveryStatus.REJECTED;
        this.reason = "patient rejected the proposal";
    }

    void markUnresolved(String reason) {
        this.status = RecoveryStatus.UNRESOLVED;
        this.reason = reason;
    }

    public Appointment getAppointment() { return appointment; }
    public Doctor getOriginalDoctor() { return originalDoctor; }
    public LocalDateTime getOriginalStart() { return originalStart; }
    public LocalDateTime getOriginalEnd() { return originalEnd; }
    public RecoveryStatus getStatus() { return status; }
    public RecoveryProposal getProposal() { return proposal; }
    public String getReason() { return reason; }

    @Override
    public String toString() {
        return "Appt#" + appointment.getAppointmentId() + " [" + appointment.getPriority() + "]"
                + " original: " + originalDoctor.getName() + " "
                + originalStart.format(TIME) + "-" + originalEnd.format(TIME)
                + (proposal == null ? "" : " | proposed: " + proposal)
                + " | " + status + " (" + reason + ")";
    }
}
