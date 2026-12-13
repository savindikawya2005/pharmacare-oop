package pharmacy.model;

import pharmacy.auth.RoleAccess;
import java.time.LocalDateTime;
import java.util.List;

// Cashier account for counter billing, sales, and customer lookups.
public class CashierUser extends User {

    public CashierUser(String fullName, String username, String email, String passwordHash) {
        super(fullName, username, email, passwordHash, "CASHIER");
    }

    public CashierUser(int userId, String fullName, String username, String email,
                       String passwordHash, boolean active,
                       LocalDateTime createdAt, LocalDateTime lastLogin) {
        super(userId, fullName, username, email, passwordHash, "CASHIER", active, createdAt, lastLogin);
    }

    @Override
    public List<String> getAllowedFeatures() {
        return RoleAccess.getFeaturesForRole("CASHIER");
    }

    @Override
    public String getRoleSummary() {
        return "Handles counter sales, billing, and viewing stock";
    }
}
