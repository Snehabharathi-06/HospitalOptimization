package scheduler.api;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** JSON body for creating or updating a doctor (an update replaces all fields). */
public record DoctorRequest(String name, String specialization,
                            LocalTime workStart,                  // e.g. "09:00"
                            LocalTime workEnd,                    // e.g. "13:00"
                            Boolean onLeave,                      // optional, defaults to false
                            List<PeriodRequest> unavailablePeriods) {  // optional

    public record PeriodRequest(LocalDateTime from, LocalDateTime to) {   // e.g. "2026-10-13T10:00"
    }

    /** Throws InvalidRequestException (HTTP 400) listing every problem found. */
    public void validateOrThrow() {
        List<String> errors = new ArrayList<>();
        FieldChecks.text(name, "name", 100, errors);
        FieldChecks.text(specialization, "specialization", 100, errors);
        FieldChecks.required(workStart, "workStart", errors);
        FieldChecks.required(workEnd, "workEnd", errors);
        if (workStart != null && workEnd != null && workStart.equals(workEnd)) {
            errors.add("workStart and workEnd cannot be identical");
        }
        if (unavailablePeriods != null) {
            for (int i = 0; i < unavailablePeriods.size(); i++) {
                PeriodRequest p = unavailablePeriods.get(i);
                String path = "unavailablePeriods[" + i + "]";
                if (p == null) {
                    errors.add(path + ": must not be null");
                    continue;
                }
                FieldChecks.required(p.from(), path + ".from", errors);
                FieldChecks.required(p.to(), path + ".to", errors);
                if (p.from() != null && p.to() != null && !p.from().isBefore(p.to())) {
                    errors.add(path + ": from must be before to");
                }
            }
        }
        FieldChecks.throwIfAny(errors);
    }
}
