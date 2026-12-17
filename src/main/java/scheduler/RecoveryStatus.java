package scheduler;

/** Where a recovery case currently stands. */
public enum RecoveryStatus {
    PENDING,      // affected appointment found, no search done yet
    PROPOSED,     // an alternative slot is being offered; waiting for the patient
    ACCEPTED,     // patient accepted; the alternative is now a confirmed booking
    REJECTED,     // patient rejected the alternative; nothing is booked
    UNRESOLVED    // no suitable slot could be offered (see reason)
}
