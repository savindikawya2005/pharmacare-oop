package pharmacy.error;

// Thrown when a username or email already exists in the database.
public class DuplicateUserException extends Exception {

    public DuplicateUserException(String message) {
        super(message);
    }
}
