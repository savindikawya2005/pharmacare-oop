package pharmacy.error;

// Custom exception thrown when a prescription action is not allowed
// (for example, trying to verify an expired prescription or dispense an unverified one).
public class InvalidPrescriptionStateException extends Exception {

    public InvalidPrescriptionStateException(String message) {
        super(message);
    }
}
