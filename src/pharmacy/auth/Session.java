package pharmacy.auth;

import pharmacy.error.AccessDeniedException;
import pharmacy.model.User;

// Keeps track of the currently logged-in user and enforces access checks.
public class Session {

    private static User currentUser;

    public static void start(User user) {
        currentUser = user;
    }

    public static void end() {
        if (currentUser != null) {
            ActivityLog.record(currentUser.getUsername(), "Logged out");
            currentUser = null;
        }
    }

    public static User getCurrentUser() {
        return currentUser;
    }

    public static boolean isLoggedIn() {
        return currentUser != null;
    }

    // Throws AccessDeniedException if no user is signed in or their role lacks access
    public static void requireAccess(String feature) throws AccessDeniedException {
        if (currentUser == null) {
            throw new AccessDeniedException("Please log in first.");
        }
        if (!currentUser.canAccess(feature)) {
            ActivityLog.record(currentUser.getUsername(), "Blocked access to " + feature);
            throw new AccessDeniedException(
                    "Access denied: " + currentUser.getRole() + " cannot access " + feature + "."
            );
        }
    }
}
