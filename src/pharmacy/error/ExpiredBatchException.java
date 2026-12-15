package pharmacy.error;

// Thrown when someone attempts to sell or dispense from an expired medicine batch.
public class ExpiredBatchException extends Exception {

    public ExpiredBatchException(String message) {
        super(message);
    }
}
