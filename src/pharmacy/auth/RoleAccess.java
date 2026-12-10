package pharmacy.auth;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;

// Stores which pharmacy modules each user role is allowed to access.
public class RoleAccess {

    public static final String MANAGE_USERS = "MANAGE_USERS";
    public static final String MEDICINES = "MEDICINES";
    public static final String PRESCRIPTIONS = "PRESCRIPTIONS";
    public static final String BILLING = "BILLING";
    public static final String SUPPLIERS = "SUPPLIERS";
    public static final String REPORTS = "REPORTS";

    // Maps each role name to its list of allowed features
    private static final HashMap<String, List<String>> rolePermissions = new HashMap<>();

    static {
        rolePermissions.put("ADMIN", Arrays.asList(
                MANAGE_USERS, MEDICINES, PRESCRIPTIONS, BILLING, SUPPLIERS, REPORTS
        ));
        rolePermissions.put("PHARMACIST", Arrays.asList(
                MEDICINES, PRESCRIPTIONS, SUPPLIERS
        ));
        rolePermissions.put("CASHIER", Arrays.asList(
                BILLING, MEDICINES
        ));
    }

    public static List<String> getFeaturesForRole(String role) {
        if (role == null) {
            return new ArrayList<>();
        }
        List<String> list = rolePermissions.get(role.toUpperCase());
        return list == null ? new ArrayList<>() : new ArrayList<>(list);
    }

    public static String[] getAllRoles() {
        return new String[] { "ADMIN", "PHARMACIST", "CASHIER" };
    }
}
