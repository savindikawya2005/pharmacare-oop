package pharmacy.auth;

import pharmacy.error.InvalidInputException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

// Validates user form fields and hashes passwords using SHA-256.
public class InputCheck {

    public static String cleanText(String value) {
        return value == null ? "" : value.trim();
    }

    public static String checkFullName(String fullName) throws InvalidInputException {
        String name = cleanText(fullName);
        if (name.length() < 2) {
            throw new InvalidInputException("Full name must be at least 2 characters.");
        }
        return name;
    }

    public static String checkUsername(String username) throws InvalidInputException {
        String user = cleanText(username).toLowerCase();
        if (!user.matches("[a-z0-9._]{3,30}")) {
            throw new InvalidInputException("Username must be 3-30 letters, numbers, dots, or underscores.");
        }
        return user;
    }

    public static String checkEmail(String email) throws InvalidInputException {
        String mail = cleanText(email).toLowerCase();
        if (!mail.matches("^[\\w.-]+@[\\w.-]+\\.[a-z]{2,}$")) {
            throw new InvalidInputException("Please enter a valid email address.");
        }
        return mail;
    }

    public static String checkPassword(String password) throws InvalidInputException {
        if (password == null || password.length() < 6) {
            throw new InvalidInputException("Password must be at least 6 characters.");
        }
        return password;
    }

    public static String checkRole(String role) throws InvalidInputException {
        String upper = cleanText(role).toUpperCase();
        if (!upper.equals("ADMIN") && !upper.equals("PHARMACIST") && !upper.equals("CASHIER")) {
            throw new InvalidInputException("Role must be ADMIN, PHARMACIST, or CASHIER.");
        }
        return upper;
    }

    public static String hashPassword(String plainPassword) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(plainPassword.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : bytes) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 algorithm not available.", e);
        }
    }
}
