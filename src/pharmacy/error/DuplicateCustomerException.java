package pharmacy.error;

// Custom exception thrown when a customer's phone number or NIC is already registered.
public class DuplicateCustomerException extends Exception {

    public DuplicateCustomerException(String message) {
        super(message);
    }
}
