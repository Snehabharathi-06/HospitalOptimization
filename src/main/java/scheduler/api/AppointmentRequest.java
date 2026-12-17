package scheduler.api;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import scheduler.Priority;

/** JSON body for creating or updating an appointment request (an update replaces all fields). */
public record AppointmentRequest(Integer patientId, String specialization,
                                 LocalDateTime requestedTime,    // e.g. "2026-10-13T10:00"
                                 Integer durationMinutes,
                                 Priority priority,              // EMERGENCY, URGENT or ROUTINE
                                 Integer waitingMinutes) {       // optional, defaults to 0

    /** Throws InvalidRequestException (HTTP 400) listing every problem found. */
    public void validateOrThrow() {
        List<String> errors = new ArrayList<>();
        FieldChecks.required(patientId, "patientId", errors);
        if (patientId != null && patientId <= 0) {
            errors.add("patientId: must be greater than 0");
        }
        FieldChecks.text(specialization, "specialization", 100, errors);
        FieldChecks.required(requestedTime, "requestedTime", errors);
        FieldChecks.required(durationMinutes, "durationMinutes", errors);
        if (durationMinutes != null && durationMinutes <= 0) {
            errors.add("durationMinutes: must be greater than 0");
        }
        FieldChecks.required(priority, "priority", errors);
        if (waitingMinutes != null && waitingMinutes < 0) {
            errors.add("waitingMinutes: must not be negative");
        }
        FieldChecks.throwIfAny(errors);
    }
}
