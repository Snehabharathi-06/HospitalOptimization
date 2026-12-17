package scheduler.api;

import java.util.List;

/** Small shared checks used by the request records. Each check adds a message instead of throwing. */
final class FieldChecks {

    private FieldChecks() {
    }

    static void text(String value, String field, int maxLength, List<String> errors) {
        if (value == null || value.isBlank()) {
            errors.add(field + ": is required and must not be blank");
        } else if (value.trim().length() > maxLength) {
            errors.add(field + ": must be at most " + maxLength + " characters");
        }
    }

    static void required(Object value, String field, List<String> errors) {
        if (value == null) {
            errors.add(field + ": is required");
        }
    }

    static void throwIfAny(List<String> errors) {
        if (!errors.isEmpty()) {
            throw new InvalidRequestException(errors);
        }
    }
}
