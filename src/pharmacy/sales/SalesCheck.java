package pharmacy.sales;

import pharmacy.error.InvalidInputException;
import pharmacy.error.PaymentException;
import pharmacy.model.PaymentMethod;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

// Validates customer, cart, discount, payment, and date filter inputs for Sales & Billing.
public class SalesCheck {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    public static String cleanText(String value) {
        return value == null ? "" : value.trim();
    }

    public static String checkCustomerName(String name) throws InvalidInputException {
        String clean = cleanText(name);
        if (clean.isEmpty()) {
            return "Walk-in Customer";
        }
        if (clean.length() < 2 || clean.length() > 100) {
            throw new InvalidInputException("Customer name must be 2 to 100 characters.");
        }
        return clean;
    }

    public static String checkCustomerPhone(String phone) throws InvalidInputException {
        String clean = cleanText(phone);
        if (clean.isEmpty()) {
            return "";
        }
        if (!clean.matches("[0-9+\\-\\s]{7,20}")) {
            throw new InvalidInputException("Customer phone must be 7-20 digits (e.g. 0771234567).");
        }
        return clean;
    }

    public static String checkPrescriptionRef(boolean rxRequired, String ref) throws InvalidInputException {
        String clean = cleanText(ref).toUpperCase();
        if (rxRequired && clean.isEmpty()) {
            throw new InvalidInputException(
                    "One or more cart items require a prescription. Please enter a Prescription Ref (e.g. RX-2026-01).");
        }
        if (clean.length() > 50) {
            throw new InvalidInputException("Prescription reference cannot exceed 50 characters.");
        }
        return clean;
    }

    public static int checkQuantity(String rawQty) throws InvalidInputException {
        String clean = cleanText(rawQty);
        if (clean.isEmpty()) {
            throw new InvalidInputException("Quantity is required.");
        }
        try {
            int qty = Integer.parseInt(clean);
            if (qty <= 0) {
                throw new InvalidInputException("Quantity must be greater than 0.");
            }
            return qty;
        } catch (NumberFormatException e) {
            throw new InvalidInputException("Quantity must be a whole number.");
        }
    }

    public static double checkDiscountPercent(String rawDiscount) throws InvalidInputException {
        String clean = cleanText(rawDiscount);
        if (clean.isEmpty()) {
            return 0.0;
        }
        try {
            double discount = Double.parseDouble(clean);
            if (discount < 0 || discount > 50) {
                throw new InvalidInputException("Discount percentage must be between 0% and 50%.");
            }
            return Math.round(discount * 100.0) / 100.0;
        } catch (NumberFormatException e) {
            throw new InvalidInputException("Discount percentage must be a valid number.");
        }
    }

    public static double checkPaymentAmount(String rawAmount, boolean allowZero) throws PaymentException {
        String clean = cleanText(rawAmount);
        if (clean.isEmpty()) {
            if (allowZero) {
                return 0.0;
            }
            throw new PaymentException("Payment amount is required.");
        }
        try {
            double amount = Double.parseDouble(clean);
            if (allowZero ? amount < 0 : amount <= 0) {
                throw new PaymentException(allowZero
                        ? "Payment amount cannot be negative."
                        : "Payment amount must be greater than 0.");
            }
            return Math.round(amount * 100.0) / 100.0;
        } catch (NumberFormatException e) {
            throw new PaymentException("Please enter a valid number for payment amount.");
        }
    }

    public static String checkPaymentReference(PaymentMethod method, String referenceNo) throws PaymentException {
        String clean = cleanText(referenceNo).toUpperCase();
        if (method != PaymentMethod.CASH && clean.length() < 3) {
            throw new PaymentException(
                    method.getLabel() + " requires a reference / approval number (at least 3 characters).");
        }
        if (clean.length() > 60) {
            throw new PaymentException("Payment reference cannot exceed 60 characters.");
        }
        return clean;
    }

    public static String checkNotes(String notes) throws InvalidInputException {
        String clean = cleanText(notes);
        if (clean.length() > 255) {
            throw new InvalidInputException("Notes cannot exceed 255 characters.");
        }
        return clean;
    }

    public static String checkVoidReason(String reason) throws InvalidInputException {
        String clean = cleanText(reason);
        if (clean.length() < 5) {
            throw new InvalidInputException("Please enter a clear void reason (at least 5 characters).");
        }
        if (clean.length() > 200) {
            throw new InvalidInputException("Void reason cannot exceed 200 characters.");
        }
        return clean;
    }

    public static LocalDate checkOptionalDate(String rawDate, String fieldName) throws InvalidInputException {
        String clean = cleanText(rawDate);
        if (clean.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(clean, DATE_FORMAT);
        } catch (DateTimeParseException e) {
            throw new InvalidInputException(fieldName + " must follow yyyy-MM-dd format (e.g. 2026-12-15).");
        }
    }
}
