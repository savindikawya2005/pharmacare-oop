package pharmacy.error;

// Custom exception thrown when a supplier code or phone number is already registered.
public class DuplicateSupplierException extends Exception {

    public DuplicateSupplierException(String message) {
        super(message);
    }
}
