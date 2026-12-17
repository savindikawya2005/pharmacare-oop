package pharmacy.error;

// Custom exception thrown when a purchase order number or receipt number already exists.
public class DuplicatePurchaseOrderException extends Exception {

    public DuplicatePurchaseOrderException(String message) {
        super(message);
    }
}
