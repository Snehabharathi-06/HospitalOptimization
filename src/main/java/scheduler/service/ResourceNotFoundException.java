package scheduler.service;

/** Thrown when a doctor or appointment with the requested ID does not exist. Becomes HTTP 404. */
public class ResourceNotFoundException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
