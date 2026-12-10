package pharmacy.model;

import java.time.LocalDateTime;
import java.util.List;

// Base class for all pharmacy users. Subclasses define role-specific access.
public abstract class User implements AccessControl {

    private int userId;
    private String fullName;
    private String username;
    private String email;
    private String passwordHash;
    private String role;
    private boolean active;
    private LocalDateTime createdAt;
    private LocalDateTime lastLogin;

    // Constructor for a new user before saving to the database
    public User(String fullName, String username, String email, String passwordHash, String role) {
        this(0, fullName, username, email, passwordHash, role, true, LocalDateTime.now(), null);
    }

    // Overloaded constructor for loading an existing user from the database
    public User(int userId, String fullName, String username, String email,
                String passwordHash, String role, boolean active,
                LocalDateTime createdAt, LocalDateTime lastLogin) {
        this.userId = userId;
        this.fullName = fullName;
        this.username = username;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
        this.active = active;
        this.createdAt = createdAt;
        this.lastLogin = lastLogin;
    }

    // Each role subclass provides its own allowed feature list and short summary
    @Override
    public abstract List<String> getAllowedFeatures();

    public abstract String getRoleSummary();

    @Override
    public boolean canAccess(String feature) {
        return getAllowedFeatures().contains(feature);
    }

    // Helper factory to create the matching subclass from a role name
    public static User createForRole(int userId, String fullName, String username, String email,
                                     String passwordHash, String role, boolean active,
                                     LocalDateTime createdAt, LocalDateTime lastLogin) {
        if ("ADMIN".equalsIgnoreCase(role)) {
            return new AdminUser(userId, fullName, username, email, passwordHash, active, createdAt, lastLogin);
        } else if ("PHARMACIST".equalsIgnoreCase(role)) {
            return new PharmacistUser(userId, fullName, username, email, passwordHash, active, createdAt, lastLogin);
        } else {
            return new CashierUser(userId, fullName, username, email, passwordHash, active, createdAt, lastLogin);
        }
    }

    public int getUserId() {
        return userId;
    }

    public void setUserId(int userId) {
        this.userId = userId;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getLastLogin() {
        return lastLogin;
    }

    public void setLastLogin(LocalDateTime lastLogin) {
        this.lastLogin = lastLogin;
    }

    @Override
    public String toString() {
        return fullName + " (" + role + ")";
    }
}
