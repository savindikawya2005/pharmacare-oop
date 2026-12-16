package pharmacy.prescription;

import pharmacy.error.InvalidInputException;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

// Helper class to validate all customer and prescription user inputs before saving to MySQL.
public class PrescriptionCheck {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    // Removes extra spaces safely even if the string is null
    public static String cleanText(String text) {
        if (text == null) {
            return "";
        }
        return text.trim();
    }

    public static String checkFullName(String name) throws InvalidInputException {
        String clean = cleanText(name);
        if (clean.length() < 2) {
            throw new InvalidInputException("Full name must be at least 2 characters.");
        }
        if (clean.length() > 100) {
            throw new InvalidInputException("Full name cannot be longer than 100 characters.");
        }
        return clean;
    }

    public static String checkPhone(String phone) throws InvalidInputException {
        String clean = cleanText(phone);
        if (clean.isEmpty()) {
            throw new InvalidInputException("Phone number is required.");
        }
        // Accepts 9 to 15 digits (optional + or - or spaces)
        if (!clean.matches("[0-9+\\-\\s]{9,15}")) {
            throw new InvalidInputException("Phone number must be 9 to 15 digits (e.g. 0771234567).");
        }
        return clean;
    }

    public static String checkNic(String nic) throws InvalidInputException {
        String clean = cleanText(nic).toUpperCase();
        if (clean.isEmpty()) {
            throw new InvalidInputException("NIC number is required.");
        }
        // Supports Sri Lankan old NIC (9 digits + V/X) or new NIC (12 digits)
        boolean oldNic = clean.matches("[0-9]{9}[VX]");
        boolean newNic = clean.matches("[0-9]{12}");
        if (!oldNic && !newNic) {
            throw new InvalidInputException("NIC must be 9 digits + V/X (e.g. 951234567V) or 12 digits.");
        }
        return clean;
    }

    public static String checkEmail(String email) throws InvalidInputException {
        String clean = cleanText(email).toLowerCase();
        if (clean.isEmpty()) {
            return ""; // Email is optional
        }
        if (!clean.matches("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) {
            throw new InvalidInputException("Please enter a valid email address (or leave it empty).");
        }
        return clean;
    }

    public static LocalDate checkDateOfBirth(String rawDate) throws InvalidInputException {
        String clean = cleanText(rawDate);
        if (clean.isEmpty()) {
            return null; // Date of birth is optional
        }
        try {
            LocalDate dob = LocalDate.parse(clean, DATE_FORMAT);
            if (dob.isAfter(LocalDate.now())) {
                throw new InvalidInputException("Date of birth cannot be in the future.");
            }
            return dob;
        } catch (DateTimeParseException e) {
            throw new InvalidInputException("Date of birth must use yyyy-MM-dd format (e.g. 1995-08-20).");
        }
    }

    public static String checkOptionalText(String text, String fieldName, int maxLength) throws InvalidInputException {
        String clean = cleanText(text);
        if (clean.length() > maxLength) {
            throw new InvalidInputException(fieldName + " cannot exceed " + maxLength + " characters.");
        }
        return clean;
    }

    public static String checkPrescriptionNo(String rxNo) throws InvalidInputException {
        String clean = cleanText(rxNo).toUpperCase();
        if (!clean.matches("[A-Z0-9-]{4,30}")) {
            throw new InvalidInputException(
                    "Prescription No must be 4-30 letters, numbers, or hyphens (e.g. RX-2026-109).");
        }
        return clean;
    }

    public static String checkDoctorName(String doctorName) throws InvalidInputException {
        String clean = cleanText(doctorName);
        if (clean.length() < 3) {
            throw new InvalidInputException("Doctor name must be at least 3 characters.");
        }
        if (clean.length() > 100) {
            throw new InvalidInputException("Doctor name cannot exceed 100 characters.");
        }
        return clean;
    }

    public static String checkDoctorLicense(String license, String prescriptionType) throws InvalidInputException {
        String clean = cleanText(license).toUpperCase();
        if ("CONTROLLED".equalsIgnoreCase(prescriptionType) && clean.length() < 4) {
            throw new InvalidInputException(
                    "Doctor SLMC license number is required for CONTROLLED prescriptions (e.g. SLMC-24510).");
        }
        if (clean.length() > 50) {
            throw new InvalidInputException("Doctor license cannot exceed 50 characters.");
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
            throw new InvalidInputException(fieldName + " must follow yyyy-MM-dd format (e.g. 2026-12-15).");
        }
    }

    public static void checkPrescriptionDates(LocalDate issueDate, LocalDate expiryDate) throws InvalidInputException {
        if (expiryDate.isBefore(issueDate)) {
            throw new InvalidInputException("Expiry date cannot be earlier than the issue date.");
        }
    }

    public static String checkDosage(String dosage) throws InvalidInputException {
        String clean = cleanText(dosage);
        if (clean.length() < 3) {
            throw new InvalidInputException("Dosage instructions must be at least 3 characters (e.g. 1 tab twice daily).");
        }
        if (clean.length() > 120) {
            throw new InvalidInputException("Dosage instructions cannot exceed 120 characters.");
        }
        return clean;
    }

    public static int checkPositiveNumber(String rawNumber, String fieldName) throws InvalidInputException {
        String clean = cleanText(rawNumber);
        if (clean.isEmpty()) {
            throw new InvalidInputException(fieldName + " is required.");
        }
        try {
            int value = Integer.parseInt(clean);
            if (value <= 0) {
                throw new InvalidInputException(fieldName + " must be greater than 0.");
            }
            return value;
        } catch (NumberFormatException e) {
            throw new InvalidInputException(fieldName + " must be a whole number.");
        }
    }

    public static String checkVerificationNotes(String notes, boolean required) throws InvalidInputException {
        String clean = cleanText(notes);
        if (required && clean.length() < 5) {
            throw new InvalidInputException("Please enter a clear reason (at least 5 characters).");
        }
        if (clean.length() > 255) {
            throw new InvalidInputException("Notes cannot exceed 255 characters.");
        }
        return clean;
    }
}
