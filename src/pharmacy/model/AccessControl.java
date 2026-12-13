package pharmacy.model;

import java.util.List;

// Defines role-based access rules for any user type in the pharmacy system.
public interface AccessControl {

    List<String> getAllowedFeatures();

    boolean canAccess(String feature);
}
