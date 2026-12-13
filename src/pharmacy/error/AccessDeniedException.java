package pharmacy.error;

// Thrown when a logged-in user tries to open or run a feature outside their role.
public class AccessDeniedException extends Exception {

    public AccessDeniedException(String message) {
        super(message);
    }
}
