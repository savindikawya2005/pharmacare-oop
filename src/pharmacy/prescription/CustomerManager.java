package pharmacy.prescription;

import pharmacy.auth.ActivityLog;
import pharmacy.auth.RoleAccess;
import pharmacy.auth.Session;
import pharmacy.db.Database;
import pharmacy.error.AccessDeniedException;
import pharmacy.error.DuplicateCustomerException;
import pharmacy.error.InvalidInputException;
import pharmacy.model.Customer;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;

// Handles all database operations for Customer profiles (Add, View, Search, Update, Deactivate, Delete).
public class CustomerManager {

    // Adds a new customer after validating all inputs and checking for duplicates
    public Customer addCustomer(String fullName, String phone, String nic, String email,
                                String rawDob, String address, String allergies, String notes)
            throws AccessDeniedException, InvalidInputException, DuplicateCustomerException, SQLException {

        // Check if logged-in user is allowed to access Prescriptions & Customers
        Session.requireAccess(RoleAccess.PRESCRIPTIONS);

        // Validate every input field
        String cleanName = PrescriptionCheck.checkFullName(fullName);
        String cleanPhone = PrescriptionCheck.checkPhone(phone);
        String cleanNic = PrescriptionCheck.checkNic(nic);
        String cleanEmail = PrescriptionCheck.checkEmail(email);
        LocalDate dob = PrescriptionCheck.checkDateOfBirth(rawDob);
        String cleanAddress = PrescriptionCheck.checkOptionalText(address, "Address", 200);
        String cleanAllergies = PrescriptionCheck.checkOptionalText(allergies, "Allergies", 255);
        if (cleanAllergies.isEmpty()) {
            cleanAllergies = "None";
        }
        String cleanNotes = PrescriptionCheck.checkOptionalText(notes, "Notes", 255);

        // Check for duplicate phone or NIC
        if (phoneOrNicExists(cleanPhone, cleanNic, -1)) {
            throw new DuplicateCustomerException(
                    "A customer with this phone number or NIC is already registered.");
        }

        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;

        try {
            conn = Database.getConnection();
            String sql = "INSERT INTO customers (full_name, phone, nic, email, date_of_birth, address, allergies, notes, active) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, 1)";
            ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, cleanName);
            ps.setString(2, cleanPhone);
            ps.setString(3, cleanNic);
            ps.setString(4, cleanEmail.isEmpty() ? null : cleanEmail);
            if (dob != null) {
                ps.setDate(5, Date.valueOf(dob));
            } else {
                ps.setDate(5, null);
            }
            ps.setString(6, cleanAddress.isEmpty() ? null : cleanAddress);
            ps.setString(7, cleanAllergies);
            ps.setString(8, cleanNotes.isEmpty() ? null : cleanNotes);

            ps.executeUpdate();

            int newId = 0;
            rs = ps.getGeneratedKeys();
            if (rs.next()) {
                newId = rs.getInt(1);
            }

            Customer newCustomer = new Customer(newId, cleanName, cleanPhone, cleanNic, cleanEmail,
                    dob, cleanAddress, cleanAllergies, cleanNotes, true, LocalDateTime.now());

            ActivityLog.record(Session.getCurrentUser().getUsername(),
                    "Registered customer: " + cleanName + " (" + cleanPhone + ")");

            return newCustomer;
        } finally {
            Database.close(conn, ps, rs);
        }
    }

    // Returns all customers ordered by newest first
    public ArrayList<Customer> getAllCustomers() throws AccessDeniedException, SQLException {
        return findCustomers("", "ALL");
    }

    // Method Overloading 1: search customers by keyword only
    public ArrayList<Customer> findCustomers(String keyword) throws AccessDeniedException, SQLException {
        return findCustomers(keyword, "ALL");
    }

    // Method Overloading 2: search customers by keyword AND filter by status/allergies
    public ArrayList<Customer> findCustomers(String keyword, String statusFilter)
            throws AccessDeniedException, SQLException {

        Session.requireAccess(RoleAccess.PRESCRIPTIONS);

        ArrayList<Customer> list = new ArrayList<Customer>();
        String search = PrescriptionCheck.cleanText(keyword);

        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;

        try {
            conn = Database.getConnection();
            String sql = "SELECT * FROM customers WHERE 1=1";
            ArrayList<Object> params = new ArrayList<Object>();

            if (!search.isEmpty()) {
                sql = sql + " AND (full_name LIKE ? OR phone LIKE ? OR nic LIKE ? OR email LIKE ? OR allergies LIKE ?)";
                String pattern = "%" + search + "%";
                params.add(pattern);
                params.add(pattern);
                params.add(pattern);
                params.add(pattern);
                params.add(pattern);
            }

            if ("ACTIVE".equalsIgnoreCase(statusFilter)) {
                sql = sql + " AND active = 1";
            } else if ("INACTIVE".equalsIgnoreCase(statusFilter)) {
                sql = sql + " AND active = 0";
            } else if ("HAS_ALLERGIES".equalsIgnoreCase(statusFilter)) {
                sql = sql + " AND allergies IS NOT NULL AND TRIM(allergies) <> '' "
                        + "AND LOWER(TRIM(allergies)) <> 'none' AND LOWER(TRIM(allergies)) <> 'n/a'";
            }

            sql = sql + " ORDER BY full_name ASC";

            ps = conn.prepareStatement(sql);
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }

            rs = ps.executeQuery();
            while (rs.next()) {
                Customer c = readCustomerFromRow(rs);
                list.add(c);
            }

            return list;
        } finally {
            Database.close(conn, ps, rs);
        }
    }

    // Gets one customer using their customer_id
    public Customer getCustomerById(int customerId) throws AccessDeniedException, SQLException {
        Session.requireAccess(RoleAccess.PRESCRIPTIONS);

        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;

        try {
            conn = Database.getConnection();
            String sql = "SELECT * FROM customers WHERE customer_id = ?";
            ps = conn.prepareStatement(sql);
            ps.setInt(1, customerId);
            rs = ps.executeQuery();

            if (rs.next()) {
                return readCustomerFromRow(rs);
            }
            return null;
        } finally {
            Database.close(conn, ps, rs);
        }
    }

    // Updates an existing customer's profile details
    public void updateCustomer(int customerId, String fullName, String phone, String nic, String email,
                               String rawDob, String address, String allergies, String notes)
            throws AccessDeniedException, InvalidInputException, DuplicateCustomerException, SQLException {

        Session.requireAccess(RoleAccess.PRESCRIPTIONS);

        if (customerId <= 0) {
            throw new InvalidInputException("Please select a customer to update.");
        }

        String cleanName = PrescriptionCheck.checkFullName(fullName);
        String cleanPhone = PrescriptionCheck.checkPhone(phone);
        String cleanNic = PrescriptionCheck.checkNic(nic);
        String cleanEmail = PrescriptionCheck.checkEmail(email);
        LocalDate dob = PrescriptionCheck.checkDateOfBirth(rawDob);
        String cleanAddress = PrescriptionCheck.checkOptionalText(address, "Address", 200);
        String cleanAllergies = PrescriptionCheck.checkOptionalText(allergies, "Allergies", 255);
        if (cleanAllergies.isEmpty()) {
            cleanAllergies = "None";
        }
        String cleanNotes = PrescriptionCheck.checkOptionalText(notes, "Notes", 255);

        if (phoneOrNicExists(cleanPhone, cleanNic, customerId)) {
            throw new DuplicateCustomerException(
                    "Another customer already uses this phone number or NIC.");
        }

        Connection conn = null;
        PreparedStatement ps = null;

        try {
            conn = Database.getConnection();
            String sql = "UPDATE customers SET full_name = ?, phone = ?, nic = ?, email = ?, "
                    + "date_of_birth = ?, address = ?, allergies = ?, notes = ? WHERE customer_id = ?";
            ps = conn.prepareStatement(sql);
            ps.setString(1, cleanName);
            ps.setString(2, cleanPhone);
            ps.setString(3, cleanNic);
            ps.setString(4, cleanEmail.isEmpty() ? null : cleanEmail);
            if (dob != null) {
                ps.setDate(5, Date.valueOf(dob));
            } else {
                ps.setDate(5, null);
            }
            ps.setString(6, cleanAddress.isEmpty() ? null : cleanAddress);
            ps.setString(7, cleanAllergies);
            ps.setString(8, cleanNotes.isEmpty() ? null : cleanNotes);
            ps.setInt(9, customerId);

            ps.executeUpdate();

            ActivityLog.record(Session.getCurrentUser().getUsername(),
                    "Updated customer ID " + customerId + " (" + cleanName + ")");
        } finally {
            Database.close(conn, ps, null);
        }
    }

    // Activates or deactivates a customer profile
    public void setCustomerActive(int customerId, boolean active)
            throws AccessDeniedException, InvalidInputException, SQLException {

        Session.requireAccess(RoleAccess.PRESCRIPTIONS);

        if (customerId <= 0) {
            throw new InvalidInputException("Please select a customer first.");
        }

        Connection conn = null;
        PreparedStatement ps = null;

        try {
            conn = Database.getConnection();
            String sql = "UPDATE customers SET active = ? WHERE customer_id = ?";
            ps = conn.prepareStatement(sql);
            ps.setBoolean(1, active);
            ps.setInt(2, customerId);
            ps.executeUpdate();

            String action = active ? "Activated" : "Deactivated";
            ActivityLog.record(Session.getCurrentUser().getUsername(),
                    action + " customer ID " + customerId);
        } finally {
            Database.close(conn, ps, null);
        }
    }

    // Deletes a customer only if they have no saved prescription history
    public void deleteCustomer(int customerId)
            throws AccessDeniedException, InvalidInputException, SQLException {

        Session.requireAccess(RoleAccess.PRESCRIPTIONS);

        if (customerId <= 0) {
            throw new InvalidInputException("Please select a customer to delete.");
        }

        if (hasPrescriptions(customerId)) {
            throw new InvalidInputException(
                    "Cannot delete this customer because they have prescription history. Please deactivate instead.");
        }

        Connection conn = null;
        PreparedStatement ps = null;

        try {
            conn = Database.getConnection();
            String sql = "DELETE FROM customers WHERE customer_id = ?";
            ps = conn.prepareStatement(sql);
            ps.setInt(1, customerId);
            ps.executeUpdate();

            ActivityLog.record(Session.getCurrentUser().getUsername(),
                    "Deleted customer ID " + customerId);
        } finally {
            Database.close(conn, ps, null);
        }
    }

    // Counts active, inactive, and allergy-flagged customers using HashMap
    public HashMap<String, Integer> countCustomersByStatus() throws AccessDeniedException, SQLException {
        Session.requireAccess(RoleAccess.PRESCRIPTIONS);

        HashMap<String, Integer> counts = new HashMap<String, Integer>();
        counts.put("TOTAL", 0);
        counts.put("ACTIVE", 0);
        counts.put("INACTIVE", 0);
        counts.put("ALLERGIES", 0);

        ArrayList<Customer> all = getAllCustomers();
        counts.put("TOTAL", all.size());

        int activeCount = 0;
        int inactiveCount = 0;
        int allergyCount = 0;

        for (int i = 0; i < all.size(); i++) {
            Customer c = all.get(i);
            if (c.isActive()) {
                activeCount++;
            } else {
                inactiveCount++;
            }
            if (c.hasAllergies()) {
                allergyCount++;
            }
        }

        counts.put("ACTIVE", activeCount);
        counts.put("INACTIVE", inactiveCount);
        counts.put("ALLERGIES", allergyCount);
        return counts;
    }

    // Helper: checks if phone or NIC already belongs to another customer
    private boolean phoneOrNicExists(String phone, String nic, int ignoreCustomerId) throws SQLException {
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;

        try {
            conn = Database.getConnection();
            String sql = "SELECT COUNT(*) FROM customers WHERE (phone = ? OR nic = ?) AND customer_id <> ?";
            ps = conn.prepareStatement(sql);
            ps.setString(1, phone);
            ps.setString(2, nic);
            ps.setInt(3, ignoreCustomerId);

            rs = ps.executeQuery();
            if (rs.next()) {
                return rs.getInt(1) > 0;
            }
            return false;
        } finally {
            Database.close(conn, ps, rs);
        }
    }

    // Helper: checks if a customer has any prescriptions in the database
    private boolean hasPrescriptions(int customerId) throws SQLException {
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;

        try {
            conn = Database.getConnection();
            String sql = "SELECT COUNT(*) FROM prescriptions WHERE customer_id = ?";
            ps = conn.prepareStatement(sql);
            ps.setInt(1, customerId);
            rs = ps.executeQuery();
            if (rs.next()) {
                return rs.getInt(1) > 0;
            }
            return false;
        } finally {
            Database.close(conn, ps, rs);
        }
    }

    // Helper: builds a Customer object from a JDBC ResultSet row
    private Customer readCustomerFromRow(ResultSet rs) throws SQLException {
        int id = rs.getInt("customer_id");
        String fullName = rs.getString("full_name");
        String phone = rs.getString("phone");
        String nic = rs.getString("nic");
        String email = rs.getString("email");
        Date dobSql = rs.getDate("date_of_birth");
        LocalDate dob = (dobSql != null) ? dobSql.toLocalDate() : null;
        String address = rs.getString("address");
        String allergies = rs.getString("allergies");
        String notes = rs.getString("notes");
        boolean active = rs.getBoolean("active");
        Timestamp createdTs = rs.getTimestamp("created_at");
        LocalDateTime createdAt = (createdTs != null) ? createdTs.toLocalDateTime() : LocalDateTime.now();

        return new Customer(
                id,
                fullName,
                phone,
                nic,
                email == null ? "" : email,
                dob,
                address == null ? "" : address,
                allergies == null ? "None" : allergies,
                notes == null ? "" : notes,
                active,
                createdAt
        );
    }
}
