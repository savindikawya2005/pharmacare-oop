package pharmacy.auth;

import pharmacy.db.Database;
import pharmacy.error.AccessDeniedException;
import pharmacy.error.DuplicateUserException;
import pharmacy.error.InvalidInputException;
import pharmacy.model.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;

// Handles login authentication and CRUD / search / filter operations for pharmacy users.
public class UserManager {

    // Authenticates a user against the MySQL users table
    public User login(String rawUsername, String rawPassword) throws InvalidInputException, SQLException {
        String username = InputCheck.cleanText(rawUsername).toLowerCase();
        if (username.isEmpty() || rawPassword == null || rawPassword.isEmpty()) {
            throw new InvalidInputException("Please enter both username and password.");
        }

        Connection conn = null;
        PreparedStatement stmt = null;
        ResultSet rs = null;

        try {
            conn = Database.getConnection();
            String sql = "SELECT * FROM users WHERE username = ?";
            stmt = conn.prepareStatement(sql);
            stmt.setString(1, username);
            rs = stmt.executeQuery();

            if (!rs.next()) {
                ActivityLog.record(username, "Failed login (unknown username)");
                throw new InvalidInputException("Invalid username or password.");
            }

            User user = readUserRow(rs);
            if (!user.isActive()) {
                ActivityLog.record(username, "Failed login (account deactivated)");
                throw new InvalidInputException("This account is deactivated. Contact an administrator.");
            }

            String enteredHash = InputCheck.hashPassword(rawPassword);
            if (!enteredHash.equals(user.getPasswordHash())) {
                ActivityLog.record(username, "Failed login (wrong password)");
                throw new InvalidInputException("Invalid username or password.");
            }

            // Record login timestamp in the database and object
            LocalDateTime now = LocalDateTime.now();
            updateLastLogin(conn, user.getUserId(), now);
            user.setLastLogin(now);

            Session.start(user);
            ActivityLog.record(user.getUsername(), "Logged in as " + user.getRole());
            return user;

        } finally {
            Database.close(conn, stmt, rs);
        }
    }

    // Adds a new user (Admin only)
    public void addUser(String fullName, String username, String email, String password, String role)
            throws AccessDeniedException, InvalidInputException, DuplicateUserException, SQLException {

        Session.requireAccess(RoleAccess.MANAGE_USERS);

        String cleanName = InputCheck.checkFullName(fullName);
        String cleanUser = InputCheck.checkUsername(username);
        String cleanEmail = InputCheck.checkEmail(email);
        String cleanPass = InputCheck.checkPassword(password);
        String cleanRole = InputCheck.checkRole(role);

        Connection conn = null;
        PreparedStatement stmt = null;

        try {
            conn = Database.getConnection();
            if (isDuplicate(conn, cleanUser, cleanEmail, 0)) {
                throw new DuplicateUserException("Username or email is already in use.");
            }

            String sql = "INSERT INTO users (full_name, username, email, password_hash, role, active, created_at) "
                       + "VALUES (?, ?, ?, ?, ?, 1, ?)";
            stmt = conn.prepareStatement(sql);
            stmt.setString(1, cleanName);
            stmt.setString(2, cleanUser);
            stmt.setString(3, cleanEmail);
            stmt.setString(4, InputCheck.hashPassword(cleanPass));
            stmt.setString(5, cleanRole);
            stmt.setTimestamp(6, Timestamp.valueOf(LocalDateTime.now()));
            stmt.executeUpdate();

            ActivityLog.record(Session.getCurrentUser().getUsername(),
                    "Added user " + cleanUser + " (" + cleanRole + ")");
        } finally {
            Database.close(conn, stmt, null);
        }
    }

    // Updates an existing user; leaves password unchanged if newPassword is blank
    public void updateUser(int userId, String fullName, String username, String email,
                           String newPassword, String role)
            throws AccessDeniedException, InvalidInputException, DuplicateUserException, SQLException {

        Session.requireAccess(RoleAccess.MANAGE_USERS);

        String cleanName = InputCheck.checkFullName(fullName);
        String cleanUser = InputCheck.checkUsername(username);
        String cleanEmail = InputCheck.checkEmail(email);
        String cleanRole = InputCheck.checkRole(role);
        boolean changePassword = newPassword != null && !newPassword.trim().isEmpty();
        if (changePassword) {
            InputCheck.checkPassword(newPassword);
        }

        Connection conn = null;
        PreparedStatement stmt = null;

        try {
            conn = Database.getConnection();
            if (isDuplicate(conn, cleanUser, cleanEmail, userId)) {
                throw new DuplicateUserException("Another user already has that username or email.");
            }

            User existing = findById(conn, userId);
            if (existing == null) {
                throw new InvalidInputException("Selected user was not found.");
            }
            if ("ADMIN".equals(existing.getRole()) && !"ADMIN".equals(cleanRole)
                    && existing.isActive() && countActiveAdmins(conn) <= 1) {
                throw new InvalidInputException("Cannot change role of the last active administrator.");
            }

            if (changePassword) {
                String sql = "UPDATE users SET full_name = ?, username = ?, email = ?, password_hash = ?, role = ? "
                           + "WHERE user_id = ?";
                stmt = conn.prepareStatement(sql);
                stmt.setString(1, cleanName);
                stmt.setString(2, cleanUser);
                stmt.setString(3, cleanEmail);
                stmt.setString(4, InputCheck.hashPassword(newPassword));
                stmt.setString(5, cleanRole);
                stmt.setInt(6, userId);
            } else {
                String sql = "UPDATE users SET full_name = ?, username = ?, email = ?, role = ? WHERE user_id = ?";
                stmt = conn.prepareStatement(sql);
                stmt.setString(1, cleanName);
                stmt.setString(2, cleanUser);
                stmt.setString(3, cleanEmail);
                stmt.setString(4, cleanRole);
                stmt.setInt(5, userId);
            }
            stmt.executeUpdate();

            ActivityLog.record(Session.getCurrentUser().getUsername(),
                    "Updated user #" + userId + " (" + cleanUser + ")");
        } finally {
            Database.close(conn, stmt, null);
        }
    }

    // Activates or deactivates a user account
    public void setUserActive(int userId, boolean active)
            throws AccessDeniedException, InvalidInputException, SQLException {

        Session.requireAccess(RoleAccess.MANAGE_USERS);

        if (!active && Session.getCurrentUser().getUserId() == userId) {
            throw new InvalidInputException("You cannot deactivate your own account.");
        }

        Connection conn = null;
        PreparedStatement stmt = null;

        try {
            conn = Database.getConnection();
            User target = findById(conn, userId);
            if (target == null) {
                throw new InvalidInputException("Selected user was not found.");
            }
            if (!active && "ADMIN".equals(target.getRole()) && target.isActive() && countActiveAdmins(conn) <= 1) {
                throw new InvalidInputException("Cannot deactivate the last active administrator.");
            }

            String sql = "UPDATE users SET active = ? WHERE user_id = ?";
            stmt = conn.prepareStatement(sql);
            stmt.setBoolean(1, active);
            stmt.setInt(2, userId);
            stmt.executeUpdate();

            String action = active ? "Activated" : "Deactivated";
            ActivityLog.record(Session.getCurrentUser().getUsername(),
                    action + " user " + target.getUsername());
        } finally {
            Database.close(conn, stmt, null);
        }
    }

    // Permanently deletes a user record
    public void deleteUser(int userId) throws AccessDeniedException, InvalidInputException, SQLException {
        Session.requireAccess(RoleAccess.MANAGE_USERS);

        if (Session.getCurrentUser().getUserId() == userId) {
            throw new InvalidInputException("You cannot delete your own account.");
        }

        Connection conn = null;
        PreparedStatement stmt = null;

        try {
            conn = Database.getConnection();
            User target = findById(conn, userId);
            if (target == null) {
                throw new InvalidInputException("Selected user was not found.");
            }
            if ("ADMIN".equals(target.getRole()) && target.isActive() && countActiveAdmins(conn) <= 1) {
                throw new InvalidInputException("Cannot delete the last active administrator.");
            }

            String sql = "DELETE FROM users WHERE user_id = ?";
            stmt = conn.prepareStatement(sql);
            stmt.setInt(1, userId);
            stmt.executeUpdate();

            ActivityLog.record(Session.getCurrentUser().getUsername(),
                    "Deleted user " + target.getUsername());
        } finally {
            Database.close(conn, stmt, null);
        }
    }

    // Loads all users from MySQL into an ArrayList
    public ArrayList<User> getAllUsers() throws AccessDeniedException, SQLException {
        Session.requireAccess(RoleAccess.MANAGE_USERS);

        ArrayList<User> users = new ArrayList<>();
        Connection conn = null;
        PreparedStatement stmt = null;
        ResultSet rs = null;

        try {
            conn = Database.getConnection();
            String sql = "SELECT * FROM users ORDER BY user_id ASC";
            stmt = conn.prepareStatement(sql);
            rs = stmt.executeQuery();

            while (rs.next()) {
                users.add(readUserRow(rs));
            }
        } finally {
            Database.close(conn, stmt, rs);
        }
        return users;
    }

    // Method overloading #1: search by keyword only
    public ArrayList<User> findUsers(String keyword) throws AccessDeniedException, SQLException {
        return findUsers(keyword, "ALL", "ALL");
    }

    // Method overloading #2: search by keyword + filter by role and active status
    public ArrayList<User> findUsers(String keyword, String roleFilter, String statusFilter)
            throws AccessDeniedException, SQLException {

        String query = InputCheck.cleanText(keyword).toLowerCase();
        ArrayList<User> allUsers = getAllUsers();
        ArrayList<User> matches = new ArrayList<>();

        for (User u : allUsers) {
            boolean textOk = query.isEmpty()
                    || u.getFullName().toLowerCase().contains(query)
                    || u.getUsername().toLowerCase().contains(query)
                    || u.getEmail().toLowerCase().contains(query);

            boolean roleOk = roleFilter == null || roleFilter.equalsIgnoreCase("ALL")
                    || u.getRole().equalsIgnoreCase(roleFilter);

            boolean statusOk = statusFilter == null || statusFilter.equalsIgnoreCase("ALL")
                    || (statusFilter.equalsIgnoreCase("ACTIVE") && u.isActive())
                    || (statusFilter.equalsIgnoreCase("INACTIVE") && !u.isActive());

            if (textOk && roleOk && statusOk) {
                matches.add(u);
            }
        }
        return matches;
    }

    // Counts how many users exist in each role using a HashMap
    public HashMap<String, Integer> countUsersByRole() throws AccessDeniedException, SQLException {
        HashMap<String, Integer> counts = new HashMap<>();
        for (String role : RoleAccess.getAllRoles()) {
            counts.put(role, 0);
        }
        for (User u : getAllUsers()) {
            counts.put(u.getRole(), counts.getOrDefault(u.getRole(), 0) + 1);
        }
        return counts;
    }

    // --- Small private helper methods ---

    private User readUserRow(ResultSet rs) throws SQLException {
        Timestamp createdTs = rs.getTimestamp("created_at");
        Timestamp loginTs = rs.getTimestamp("last_login");

        return User.createForRole(
                rs.getInt("user_id"),
                rs.getString("full_name"),
                rs.getString("username"),
                rs.getString("email"),
                rs.getString("password_hash"),
                rs.getString("role"),
                rs.getBoolean("active"),
                createdTs != null ? createdTs.toLocalDateTime() : null,
                loginTs != null ? loginTs.toLocalDateTime() : null
        );
    }

    private void updateLastLogin(Connection conn, int userId, LocalDateTime time) throws SQLException {
        PreparedStatement stmt = null;
        try {
            stmt = conn.prepareStatement("UPDATE users SET last_login = ? WHERE user_id = ?");
            stmt.setTimestamp(1, Timestamp.valueOf(time));
            stmt.setInt(2, userId);
            stmt.executeUpdate();
        } finally {
            Database.close(null, stmt, null);
        }
    }

    private boolean isDuplicate(Connection conn, String username, String email, int ignoreUserId)
            throws SQLException {
        PreparedStatement stmt = null;
        ResultSet rs = null;
        try {
            String sql = "SELECT COUNT(*) FROM users WHERE (username = ? OR email = ?) AND user_id <> ?";
            stmt = conn.prepareStatement(sql);
            stmt.setString(1, username);
            stmt.setString(2, email);
            stmt.setInt(3, ignoreUserId);
            rs = stmt.executeQuery();
            return rs.next() && rs.getInt(1) > 0;
        } finally {
            Database.close(null, stmt, rs);
        }
    }

    private User findById(Connection conn, int userId) throws SQLException {
        PreparedStatement stmt = null;
        ResultSet rs = null;
        try {
            stmt = conn.prepareStatement("SELECT * FROM users WHERE user_id = ?");
            stmt.setInt(1, userId);
            rs = stmt.executeQuery();
            return rs.next() ? readUserRow(rs) : null;
        } finally {
            Database.close(null, stmt, rs);
        }
    }

    private int countActiveAdmins(Connection conn) throws SQLException {
        PreparedStatement stmt = null;
        ResultSet rs = null;
        try {
            stmt = conn.prepareStatement("SELECT COUNT(*) FROM users WHERE role = 'ADMIN' AND active = 1");
            rs = stmt.executeQuery();
            return rs.next() ? rs.getInt(1) : 0;
        } finally {
            Database.close(null, stmt, rs);
        }
    }
}
