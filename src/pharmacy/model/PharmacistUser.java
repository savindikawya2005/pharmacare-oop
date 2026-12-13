package pharmacy.model;

import pharmacy.auth.RoleAccess;
import java.time.LocalDateTime;
import java.util.List;

// Pharmacist account for medicine stock, prescriptions, and supplier orders.
public class PharmacistUser extends User {

    public PharmacistUser(String fullName, String username, String email, String passwordHash) {
        super(fullName, username, email, passwordHash, "PHARMACIST");
    }

    public PharmacistUser(int userId, String fullName, String username, String email,
                          String passwordHash, boolean active,
                          LocalDateTime createdAt, LocalDateTime lastLogin) {
        super(userId, fullName, username, email, passwordHash, "PHARMACIST", active, createdAt, lastLogin);
    }

    @Override
    public List<String> getAllowedFeatures() {
        return RoleAccess.getFeaturesForRole("PHARMACIST");
    }

    @Override
    public String getRoleSummary() {
        return "Manages prescriptions, medicine inventory, and suppliers";
    }
}
