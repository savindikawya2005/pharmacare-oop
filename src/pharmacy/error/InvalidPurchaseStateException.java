package pharmacy.error;

// Custom exception thrown when a purchase order operation is invalid for its current status.
public class InvalidPurchaseStateException extends Exception {

    public InvalidPurchaseStateException(String message) {
        super(message);
    }
}
