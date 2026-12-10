package pharmacy.model;

import pharmacy.auth.RoleAccess;
import java.time.LocalDateTime;
import java.util.List;

// Administrator account with full access to all pharmacy modules.
public class AdminUser extends User {

    public AdminUser(String fullName, String username, String email, String passwordHash) {
        super(fullName, username, email, passwordHash, "ADMIN");
    }

    public AdminUser(int userId, String fullName, String username, String email,
                     String passwordHash, boolean active,
                     LocalDateTime createdAt, LocalDateTime lastLogin) {
        super(userId, fullName, username, email, passwordHash, "ADMIN", active, createdAt, lastLogin);
    }

    @Override
    public List<String> getAllowedFeatures() {
        return RoleAccess.getFeaturesForRole("ADMIN");
    }

    @Override
    public String getRoleSummary() {
        return "Full system access including user and role management";
    }
}
