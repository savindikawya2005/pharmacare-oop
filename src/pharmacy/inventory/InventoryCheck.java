package pharmacy.inventory;

import pharmacy.error.InvalidInputException;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

// Validates medicine, batch, and stock adjustment fields before database operations.
public class InventoryCheck {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    public static String cleanText(String value) {
        return value == null ? "" : value.trim();
    }

    public static String checkMedicineCode(String code) throws InvalidInputException {
        String clean = cleanText(code).toUpperCase();
        if (!clean.matches("[A-Z0-9-]{3,30}")) {
            throw new InvalidInputException(
                    "Medicine code must be 3-30 letters, numbers, or hyphens (e.g. MED-101).");
        }
        return clean;
    }

    public static String checkMedicineName(String name) throws InvalidInputException {
        String clean = cleanText(name);
        if (clean.length() < 2) {
            throw new InvalidInputException("Medicine name must be at least 2 characters.");
        }
        return clean;
    }

    public static String checkStrength(String strength) throws InvalidInputException {
        String clean = cleanText(strength);
        if (clean.isEmpty()) {
            throw new InvalidInputException("Strength is required (e.g. 500mg or 100ml).");
        }
        return clean;
    }

    public static String checkManufacturer(String manufacturer) throws InvalidInputException {
        String clean = cleanText(manufacturer);
        if (clean.length() < 2) {
            throw new InvalidInputException("Manufacturer name must be at least 2 characters.");
        }
        return clean;
    }

    public static double checkSellingPrice(String rawPrice) throws InvalidInputException {
        String clean = cleanText(rawPrice);
        if (clean.isEmpty()) {
            throw new InvalidInputException("Selling price is required.");
        }
        try {
            double price = Double.parseDouble(clean);
            if (price <= 0) {
                throw new InvalidInputException("Selling price must be greater than 0.");
            }
            return Math.round(price * 100.0) / 100.0;
        } catch (NumberFormatException e) {
            throw new InvalidInputException("Please enter a valid number for selling price.");
        }
    }

    public static int checkReorderLevel(String rawReorder) throws InvalidInputException {
        String clean = cleanText(rawReorder);
        if (clean.isEmpty()) {
            throw new InvalidInputException("Reorder level is required.");
        }
        try {
            int level = Integer.parseInt(clean);
            if (level < 0) {
                throw new InvalidInputException("Reorder level cannot be negative.");
            }
            return level;
        } catch (NumberFormatException e) {
            throw new InvalidInputException("Reorder level must be a whole number.");
        }
    }

    public static String checkBatchNo(String batchNo) throws InvalidInputException {
        String clean = cleanText(batchNo).toUpperCase();
        if (!clean.matches("[A-Z0-9._/-]{2,50}")) {
            throw new InvalidInputException("Batch number must be 2-50 valid characters (e.g. PCM-2026-A).");
        }
        return clean;
    }

    public static int checkQuantity(String rawQty, boolean allowZero) throws InvalidInputException {
        String clean = cleanText(rawQty);
        if (clean.isEmpty()) {
            throw new InvalidInputException("Quantity is required.");
        }
        try {
            int qty = Integer.parseInt(clean);
            if (allowZero ? qty < 0 : qty <= 0) {
                throw new InvalidInputException(
                        allowZero ? "Quantity cannot be negative." : "Quantity must be greater than 0.");
            }
            return qty;
        } catch (NumberFormatException e) {
            throw new InvalidInputException("Quantity must be a whole number.");
        }
    }

    public static LocalDate checkDate(String rawDate, String fieldName) throws InvalidInputException {
        String clean = cleanText(rawDate);
        if (clean.isEmpty()) {
            throw new InvalidInputException(fieldName + " is required (format: yyyy-MM-dd).");
        }
        try {
            return LocalDate.parse(clean, DATE_FORMAT);
        } catch (DateTimeParseException e) {
            throw new InvalidInputException(fieldName + " must follow yyyy-MM-dd format (e.g. 2027-06-30).");
        }
    }

    public static int checkAdjustmentChange(String rawChange) throws InvalidInputException {
        String clean = cleanText(rawChange);
        if (clean.isEmpty()) {
            throw new InvalidInputException("Enter a positive or negative adjustment quantity (e.g. -5 or 10).");
        }
        try {
            int change = Integer.parseInt(clean);
            if (change == 0) {
                throw new InvalidInputException("Adjustment quantity cannot be 0.");
            }
            return change;
        } catch (NumberFormatException e) {
            throw new InvalidInputException("Adjustment quantity must be a whole number.");
        }
    }

    public static String checkAdjustmentReason(String reason) throws InvalidInputException {
        String clean = cleanText(reason);
        if (clean.length() < 4) {
            throw new InvalidInputException("Please provide a clear reason (at least 4 characters).");
        }
        return clean;
    }
}
