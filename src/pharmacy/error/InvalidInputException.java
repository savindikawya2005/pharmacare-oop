package pharmacy.error;

// Thrown when user input is missing or does not follow the required format.
public class InvalidInputException extends Exception {

    public InvalidInputException(String message) {
        super(message);
    }
}
