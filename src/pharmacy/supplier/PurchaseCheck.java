package pharmacy.supplier;

import pharmacy.error.InvalidInputException;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

// Validation helper for supplier profiles, purchase orders, and stock receipt inputs.
public class PurchaseCheck {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    public static String cleanText(String text) {
        return text == null ? "" : text.trim();
    }

    public static String checkSupplierCode(String code) throws InvalidInputException {
        String clean = cleanText(code).toUpperCase();
        if (!clean.matches("[A-Z0-9-]{3,30}")) {
            throw new InvalidInputException(
                    "Supplier code must be 3-30 letters, digits, or hyphens (e.g. SUP-101).");
        }
        return clean;
    }

    public static String checkCompanyName(String name) throws InvalidInputException {
        String clean = cleanText(name);
        if (clean.length() < 2) {
            throw new InvalidInputException("Company name must be at least 2 characters.");
        }
        if (clean.length() > 120) {
            throw new InvalidInputException("Company name cannot exceed 120 characters.");
        }
        return clean;
    }

    public static String checkContactPerson(String person) throws InvalidInputException {
        String clean = cleanText(person);
        if (clean.length() < 2) {
            throw new InvalidInputException("Contact person name must be at least 2 characters.");
        }
        if (clean.length() > 100) {
            throw new InvalidInputException("Contact person name cannot exceed 100 characters.");
        }
        return clean;
    }

    public static String checkPhone(String phone) throws InvalidInputException {
        String clean = cleanText(phone);
        if (clean.isEmpty()) {
            throw new InvalidInputException("Phone number is required.");
        }
        if (!clean.matches("[0-9+\\-\\s]{9,15}")) {
            throw new InvalidInputException("Phone number must be 9 to 15 digits (e.g. 0112691234).");
        }
        return clean;
    }

    public static String checkEmail(String email) throws InvalidInputException {
        String clean = cleanText(email).toLowerCase();
        if (clean.isEmpty()) {
            return "";
        }
        if (!clean.matches("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) {
            throw new InvalidInputException("Please enter a valid email address (or leave it empty).");
        }
        return clean;
    }

    public static String checkOptionalText(String text, String fieldName, int maxLength)
            throws InvalidInputException {
        String clean = cleanText(text);
        if (clean.length() > maxLength) {
            throw new InvalidInputException(fieldName + " cannot exceed " + maxLength + " characters.");
        }
        return clean;
    }

    public static String checkPoNumber(String poNumber) throws InvalidInputException {
        String clean = cleanText(poNumber).toUpperCase();
        if (!clean.matches("[A-Z0-9-]{4,30}")) {
            throw new InvalidInputException(
                    "PO number must be 4-30 letters, digits, or hyphens (e.g. PO-2026-106).");
        }
        return clean;
    }

    public static String checkReceiptNumber(String receiptNo) throws InvalidInputException {
        String clean = cleanText(receiptNo).toUpperCase();
        if (!clean.matches("[A-Z0-9-]{4,30}")) {
            throw new InvalidInputException(
                    "Receipt number must be 4-30 letters, digits, or hyphens (e.g. GRN-2026-103).");
        }
        return clean;
    }

    public static String checkBatchNo(String batchNo) throws InvalidInputException {
        String clean = cleanText(batchNo).toUpperCase();
        if (!clean.matches("[A-Z0-9-]{3,50}")) {
            throw new InvalidInputException(
                    "Batch number must be 3-50 letters, digits, or hyphens (e.g. PCM-2026-B).");
        }
        return clean;
    }

    public static LocalDate checkRequiredDate(String rawDate, String fieldName) throws InvalidInputException {
        String clean = cleanText(rawDate);
        if (clean.isEmpty()) {
            throw new InvalidInputException(fieldName + " is required (format: yyyy-MM-dd).");
        }
        try {
            return LocalDate.parse(clean, DATE_FORMAT);
        } catch (DateTimeParseException e) {
            throw new InvalidInputException(fieldName + " must follow yyyy-MM-dd format (e.g. 2026-12-20).");
        }
    }

    public static LocalDate checkOptionalDate(String rawDate, String fieldName) throws InvalidInputException {
        String clean = cleanText(rawDate);
        if (clean.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(clean, DATE_FORMAT);
        } catch (DateTimeParseException e) {
            throw new InvalidInputException(fieldName + " must follow yyyy-MM-dd format (e.g. 2026-12-25).");
        }
    }

    public static void checkOrderDates(LocalDate orderDate, LocalDate expectedDate)
            throws InvalidInputException {
        if (expectedDate != null && expectedDate.isBefore(orderDate)) {
            throw new InvalidInputException("Expected delivery date cannot be earlier than the order date.");
        }
    }

    public static LocalDate checkExpiryDateForReceipt(String rawDate) throws InvalidInputException {
        LocalDate expiry = checkRequiredDate(rawDate, "Batch expiry date");
        if (expiry.isBefore(LocalDate.now())) {
            throw new InvalidInputException(
                    "Batch expiry date (" + expiry + ") cannot be in the past. Expired stock cannot be received.");
        }
        return expiry;
    }

    public static int checkPositiveInt(String rawNumber, String fieldName) throws InvalidInputException {
        String clean = cleanText(rawNumber);
        if (clean.isEmpty()) {
            throw new InvalidInputException(fieldName + " is required.");
        }
        try {
            int val = Integer.parseInt(clean);
            if (val <= 0) {
                throw new InvalidInputException(fieldName + " must be greater than 0.");
            }
            return val;
        } catch (NumberFormatException e) {
            throw new InvalidInputException(fieldName + " must be a whole number.");
        }
    }

    public static double checkUnitCost(String rawCost) throws InvalidInputException {
        String clean = cleanText(rawCost);
        if (clean.isEmpty()) {
            throw new InvalidInputException("Unit cost is required.");
        }
        try {
            double cost = Double.parseDouble(clean);
            if (cost <= 0) {
                throw new InvalidInputException("Unit cost must be greater than 0.");
            }
            return Math.round(cost * 100.0) / 100.0;
        } catch (NumberFormatException e) {
            throw new InvalidInputException("Unit cost must be a valid decimal number.");
        }
    }

    public static String checkCancelReason(String reason) throws InvalidInputException {
        String clean = cleanText(reason);
        if (clean.length() < 5) {
            throw new InvalidInputException("Please provide a cancellation reason (at least 5 characters).");
        }
        if (clean.length() > 200) {
            throw new InvalidInputException("Cancellation reason cannot exceed 200 characters.");
        }
        return clean;
    }
}
