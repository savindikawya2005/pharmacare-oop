package pharmacy.error;

// Custom exception thrown when a prescription number already exists in the database.
public class DuplicatePrescriptionException extends Exception {

    public DuplicatePrescriptionException(String message) {
        super(message);
    }
}
