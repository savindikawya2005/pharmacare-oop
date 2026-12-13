package pharmacy.error;

// Thrown when a medicine code or batch number already exists for the same record.
public class DuplicateMedicineException extends Exception {

    public DuplicateMedicineException(String message) {
        super(message);
    }
}
