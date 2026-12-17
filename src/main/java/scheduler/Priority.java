package scheduler;

/**
 * Urgency categories. A higher level means more urgent.
 * In the real system this value is set by AUTHORIZED STAFF (triage nurse,
 * doctor, receptionist), never chosen freely by the patient.
 */
public enum Priority {
    EMERGENCY(3),
    URGENT(2),
    ROUTINE(1);

    private final int level;

    Priority(int level) {
        this.level = level;
    }

    public int getLevel() {
        return level;
    }
}
