package pharmacy.error;

// Thrown when requested quantity exceeds available non-expired stock.
public class InsufficientStockException extends Exception {

    public InsufficientStockException(String message) {
        super(message);
    }
}
