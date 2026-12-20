package pharmacy.reports;

import pharmacy.error.InvalidInputException;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

// Validates report filters, date ranges, and saved report preset inputs (Member 6).
public class ReportCheck {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    public static String cleanText(String value) {
        return value == null ? "" : value.trim();
    }

    public static String checkReportCode(String code) throws InvalidInputException {
        String clean = cleanText(code).toUpperCase();
        if (!clean.matches("[A-Z0-9-]{3,30}")) {
            throw new InvalidInputException(
                    "Report code must be 3-30 uppercase letters, numbers, or hyphens (e.g. RPT-SLS-001).");
        }
        return clean;
    }

    public static String checkTitle(String title) throws InvalidInputException {
        String clean = cleanText(title);
        if (clean.length() < 3 || clean.length() > 120) {
            throw new InvalidInputException("Report title must be between 3 and 120 characters.");
        }
        return clean;
    }

    public static String checkOptionalText(String value, String fieldName, int maxLength)
            throws InvalidInputException {
        String clean = cleanText(value);
        if (clean.length() > maxLength) {
            throw new InvalidInputException(fieldName + " cannot exceed " + maxLength + " characters.");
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
            throw new InvalidInputException(fieldName + " must use format yyyy-MM-dd (e.g. 2026-12-17).");
        }
    }

    public static void checkDateRange(LocalDate startDate, LocalDate endDate) throws InvalidInputException {
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new InvalidInputException("Start date (" + startDate + ") cannot be after end date (" + endDate + ").");
        }
    }

    public static int checkExpiryWindowDays(String rawDays) throws InvalidInputException {
        String clean = cleanText(rawDays);
        if (clean.isEmpty()) {
            throw new InvalidInputException("Expiry warning window (days) is required.");
        }
        try {
            int days = Integer.parseInt(clean);
            if (days < 1 || days > 365) {
                throw new InvalidInputException("Expiry warning window must be between 1 and 365 days.");
            }
            return days;
        } catch (NumberFormatException e) {
            throw new InvalidInputException("Expiry warning window must be a whole number of days.");
        }
    }

    public static String escapeCsv(String value) {
        if (value == null) {
            return "";
        }
        boolean needsQuotes = value.contains(",") || value.contains("\"")
                || value.contains("\n") || value.contains("\r");
        String escaped = value.replace("\"", "\"\"");
        return needsQuotes ? "\"" + escaped + "\"" : escaped;
    }
}
