package pharmacy.error;

// Thrown when attempting to save a report preset with an existing report code.
public class DuplicateReportException extends Exception {

    public DuplicateReportException(String message) {
        super(message);
    }
}
