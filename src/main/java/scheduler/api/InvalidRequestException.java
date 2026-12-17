package scheduler.api;

import java.util.List;

/** Thrown when the request body is readable JSON but its values are not acceptable. Becomes HTTP 400. */
public class InvalidRequestException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    private final transient List<String> messages;

    public InvalidRequestException(List<String> messages) {
        super(String.join("; ", messages));
        this.messages = List.copyOf(messages);
    }

    public List<String> getMessages() {
        return messages;
    }
}
