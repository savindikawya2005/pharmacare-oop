package pharmacy.supplier;

import pharmacy.auth.ActivityLog;
import pharmacy.auth.RoleAccess;
import pharmacy.auth.Session;
import pharmacy.db.Database;
import pharmacy.error.AccessDeniedException;
import pharmacy.error.DuplicateSupplierException;
import pharmacy.error.InvalidInputException;
import pharmacy.model.Supplier;
import pharmacy.model.SupplierType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;

// Manages supplier profiles (Add, View, Search, Filter, Update, Activate/Deactivate, Delete).
public class SupplierManager {

    public Supplier addSupplier(String supplierCode, String companyName, String contactPerson,
                                String phone, String email, String address, SupplierType supplierType,
                                String paymentTerms, String notes)
            throws AccessDeniedException, InvalidInputException, DuplicateSupplierException, SQLException {

        Session.requireAccess(RoleAccess.SUPPLIERS);

        String cleanCode = PurchaseCheck.checkSupplierCode(supplierCode);
        String cleanCompany = PurchaseCheck.checkCompanyName(companyName);
        String cleanContact = PurchaseCheck.checkContactPerson(contactPerson);
        String cleanPhone = PurchaseCheck.checkPhone(phone);
        String cleanEmail = PurchaseCheck.checkEmail(email);
        String cleanAddress = PurchaseCheck.checkOptionalText(address, "Address", 200);
        SupplierType safeType = supplierType != null ? supplierType : SupplierType.DISTRIBUTOR;
        String cleanTerms = PurchaseCheck.checkOptionalText(paymentTerms, "Payment terms", 80);
        String cleanNotes = PurchaseCheck.checkOptionalText(notes, "Notes", 255);

        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;

        try {
            conn = Database.getConnection();
            if (isCodeOrPhoneTaken(conn, cleanCode, cleanPhone, 0)) {
                throw new DuplicateSupplierException(
                        "A supplier with code '" + cleanCode + "' or phone '" + cleanPhone + "' already exists.");
            }

            String sql = "INSERT INTO suppliers (supplier_code, company_name, contact_person, phone, email, "
                    + "address, supplier_type, payment_terms, notes, active, created_at) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 1, ?)";
            ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, cleanCode);
            ps.setString(2, cleanCompany);
            ps.setString(3, cleanContact);
            ps.setString(4, cleanPhone);
            ps.setString(5, cleanEmail.isEmpty() ? null : cleanEmail);
            ps.setString(6, cleanAddress.isEmpty() ? null : cleanAddress);
            ps.setString(7, safeType.name());
            ps.setString(8, cleanTerms.isEmpty() ? null : cleanTerms);
            ps.setString(9, cleanNotes.isEmpty() ? null : cleanNotes);
            ps.setTimestamp(10, Timestamp.valueOf(LocalDateTime.now()));
            ps.executeUpdate();

            int newId = 0;
            rs = ps.getGeneratedKeys();
            if (rs.next()) {
                newId = rs.getInt(1);
            }

            Supplier created = new Supplier(newId, cleanCode, cleanCompany, cleanContact, cleanPhone,
                    cleanEmail, cleanAddress, safeType, cleanTerms, cleanNotes, true, LocalDateTime.now());

            ActivityLog.record(currentUsername(), "Added supplier " + cleanCode + " (" + cleanCompany + ")");
            return created;
        } finally {
            Database.close(conn, ps, rs);
        }
    }

    public void updateSupplier(int supplierId, String supplierCode, String companyName, String contactPerson,
                               String phone, String email, String address, SupplierType supplierType,
                               String paymentTerms, String notes)
            throws AccessDeniedException, InvalidInputException, DuplicateSupplierException, SQLException {

        Session.requireAccess(RoleAccess.SUPPLIERS);

        if (supplierId <= 0) {
            throw new InvalidInputException("Please select a supplier from the table first.");
        }

        String cleanCode = PurchaseCheck.checkSupplierCode(supplierCode);
        String cleanCompany = PurchaseCheck.checkCompanyName(companyName);
        String cleanContact = PurchaseCheck.checkContactPerson(contactPerson);
        String cleanPhone = PurchaseCheck.checkPhone(phone);
        String cleanEmail = PurchaseCheck.checkEmail(email);
        String cleanAddress = PurchaseCheck.checkOptionalText(address, "Address", 200);
        SupplierType safeType = supplierType != null ? supplierType : SupplierType.DISTRIBUTOR;
        String cleanTerms = PurchaseCheck.checkOptionalText(paymentTerms, "Payment terms", 80);
        String cleanNotes = PurchaseCheck.checkOptionalText(notes, "Notes", 255);

        Connection conn = null;
        PreparedStatement ps = null;

        try {
            conn = Database.getConnection();
            if (findSupplierById(conn, supplierId) == null) {
                throw new InvalidInputException("Selected supplier was not found.");
            }
            if (isCodeOrPhoneTaken(conn, cleanCode, cleanPhone, supplierId)) {
                throw new DuplicateSupplierException(
                        "Another supplier already uses code '" + cleanCode + "' or phone '" + cleanPhone + "'.");
            }

            String sql = "UPDATE suppliers SET supplier_code = ?, company_name = ?, contact_person = ?, "
                    + "phone = ?, email = ?, address = ?, supplier_type = ?, payment_terms = ?, notes = ? "
                    + "WHERE supplier_id = ?";
            ps = conn.prepareStatement(sql);
            ps.setString(1, cleanCode);
            ps.setString(2, cleanCompany);
            ps.setString(3, cleanContact);
            ps.setString(4, cleanPhone);
            ps.setString(5, cleanEmail.isEmpty() ? null : cleanEmail);
            ps.setString(6, cleanAddress.isEmpty() ? null : cleanAddress);
            ps.setString(7, safeType.name());
            ps.setString(8, cleanTerms.isEmpty() ? null : cleanTerms);
            ps.setString(9, cleanNotes.isEmpty() ? null : cleanNotes);
            ps.setInt(10, supplierId);
            ps.executeUpdate();

            ActivityLog.record(currentUsername(), "Updated supplier " + cleanCode + " (#" + supplierId + ")");
        } finally {
            Database.close(conn, ps, null);
        }
    }

    public void setSupplierActive(int supplierId, boolean active)
            throws AccessDeniedException, InvalidInputException, SQLException {

        Session.requireAccess(RoleAccess.SUPPLIERS);

        Connection conn = null;
        PreparedStatement ps = null;

        try {
            conn = Database.getConnection();
            Supplier existing = findSupplierById(conn, supplierId);
            if (existing == null) {
                throw new InvalidInputException("Selected supplier was not found.");
            }

            ps = conn.prepareStatement("UPDATE suppliers SET active = ? WHERE supplier_id = ?");
            ps.setBoolean(1, active);
            ps.setInt(2, supplierId);
            ps.executeUpdate();

            String action = active ? "Activated" : "Deactivated";
            ActivityLog.record(currentUsername(), action + " supplier " + existing.getSupplierCode());
        } finally {
            Database.close(conn, ps, null);
        }
    }

    public void deleteSupplier(int supplierId)
            throws AccessDeniedException, InvalidInputException, SQLException {

        Session.requireAccess(RoleAccess.SUPPLIERS);

        Connection conn = null;
        PreparedStatement ps = null;

        try {
            conn = Database.getConnection();
            Supplier existing = findSupplierById(conn, supplierId);
            if (existing == null) {
                throw new InvalidInputException("Selected supplier was not found.");
            }
            if (countOrdersForSupplier(conn, supplierId) > 0) {
                throw new InvalidInputException(
                        "Cannot delete a supplier that has purchase orders. Deactivate the supplier instead.");
            }

            ps = conn.prepareStatement("DELETE FROM suppliers WHERE supplier_id = ?");
            ps.setInt(1, supplierId);
            ps.executeUpdate();

            ActivityLog.record(currentUsername(), "Deleted supplier " + existing.getSupplierCode());
        } finally {
            Database.close(conn, ps, null);
        }
    }

    public ArrayList<Supplier> getAllSuppliers() throws AccessDeniedException, SQLException {
        return findSuppliers("", "ALL", null);
    }

    public ArrayList<Supplier> getActiveSuppliers() throws AccessDeniedException, SQLException {
        return findSuppliers("", "ACTIVE", null);
    }

    // Method Overloading 1: keyword search only
    public ArrayList<Supplier> findSuppliers(String keyword) throws AccessDeniedException, SQLException {
        return findSuppliers(keyword, "ALL", null);
    }

    // Method Overloading 2: keyword search + status + supplier type filter
    public ArrayList<Supplier> findSuppliers(String keyword, String statusFilter, SupplierType typeFilter)
            throws AccessDeniedException, SQLException {

        Session.requireAccess(RoleAccess.SUPPLIERS);

        String query = PurchaseCheck.cleanText(keyword).toLowerCase();
        ArrayList<Supplier> list = new ArrayList<>();

        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;

        try {
            conn = Database.getConnection();
            ps = conn.prepareStatement("SELECT * FROM suppliers ORDER BY company_name ASC, supplier_id ASC");
            rs = ps.executeQuery();

            while (rs.next()) {
                Supplier s = readSupplierRow(rs);
                boolean textOk = query.isEmpty()
                        || s.getSupplierCode().toLowerCase().contains(query)
                        || s.getCompanyName().toLowerCase().contains(query)
                        || s.getContactPerson().toLowerCase().contains(query)
                        || s.getPhone().toLowerCase().contains(query)
                        || s.getEmail().toLowerCase().contains(query);

                boolean statusOk = matchesStatusFilter(s, statusFilter);
                boolean typeOk = typeFilter == null || s.getSupplierType() == typeFilter;

                if (textOk && statusOk && typeOk) {
                    list.add(s);
                }
            }
        } finally {
            Database.close(conn, ps, rs);
        }
        return list;
    }

    public Supplier getSupplierById(int supplierId) throws AccessDeniedException, SQLException {
        Session.requireAccess(RoleAccess.SUPPLIERS);

        Connection conn = null;
        try {
            conn = Database.getConnection();
            return findSupplierById(conn, supplierId);
        } finally {
            Database.close(conn, null, null);
        }
    }

    public HashMap<SupplierType, Integer> countSuppliersByType()
            throws AccessDeniedException, SQLException {

        HashMap<SupplierType, Integer> counts = new HashMap<>();
        for (SupplierType type : SupplierType.values()) {
            counts.put(type, 0);
        }
        for (Supplier supplier : getAllSuppliers()) {
            counts.put(supplier.getSupplierType(), counts.getOrDefault(supplier.getSupplierType(), 0) + 1);
        }
        return counts;
    }

    // --- Private helper methods ---

    private boolean matchesStatusFilter(Supplier supplier, String statusFilter) {
        if (statusFilter == null || "ALL".equalsIgnoreCase(statusFilter)) {
            return true;
        }
        if ("ACTIVE".equalsIgnoreCase(statusFilter)) {
            return supplier.isActive();
        }
        if ("INACTIVE".equalsIgnoreCase(statusFilter)) {
            return !supplier.isActive();
        }
        return true;
    }

    private boolean isCodeOrPhoneTaken(Connection conn, String code, String phone, int excludeSupplierId)
            throws SQLException {
        PreparedStatement ps = null;
        ResultSet rs = null;
        try {
            String sql = "SELECT COUNT(*) FROM suppliers "
                    + "WHERE (UPPER(supplier_code) = ? OR phone = ?) AND supplier_id <> ?";
            ps = conn.prepareStatement(sql);
            ps.setString(1, code.toUpperCase());
            ps.setString(2, phone);
            ps.setInt(3, excludeSupplierId);
            rs = ps.executeQuery();
            return rs.next() && rs.getInt(1) > 0;
        } finally {
            Database.close(null, ps, rs);
        }
    }

    private int countOrdersForSupplier(Connection conn, int supplierId) throws SQLException {
        PreparedStatement ps = null;
        ResultSet rs = null;
        try {
            ps = conn.prepareStatement("SELECT COUNT(*) FROM purchase_orders WHERE supplier_id = ?");
            ps.setInt(1, supplierId);
            rs = ps.executeQuery();
            return rs.next() ? rs.getInt(1) : 0;
        } finally {
            Database.close(null, ps, rs);
        }
    }

    private Supplier findSupplierById(Connection conn, int supplierId) throws SQLException {
        PreparedStatement ps = null;
        ResultSet rs = null;
        try {
            ps = conn.prepareStatement("SELECT * FROM suppliers WHERE supplier_id = ?");
            ps.setInt(1, supplierId);
            rs = ps.executeQuery();
            return rs.next() ? readSupplierRow(rs) : null;
        } finally {
            Database.close(null, ps, rs);
        }
    }

    private Supplier readSupplierRow(ResultSet rs) throws SQLException {
        Timestamp createdTs = rs.getTimestamp("created_at");
        String email = rs.getString("email");
        String address = rs.getString("address");
        String terms = rs.getString("payment_terms");
        String notes = rs.getString("notes");

        return new Supplier(
                rs.getInt("supplier_id"),
                rs.getString("supplier_code"),
                rs.getString("company_name"),
                rs.getString("contact_person"),
                rs.getString("phone"),
                email != null ? email : "",
                address != null ? address : "",
                SupplierType.fromText(rs.getString("supplier_type")),
                terms != null ? terms : "",
                notes != null ? notes : "",
                rs.getBoolean("active"),
                createdTs != null ? createdTs.toLocalDateTime() : LocalDateTime.now()
        );
    }

    private String currentUsername() {
        return Session.getCurrentUser() != null ? Session.getCurrentUser().getUsername() : "system";
    }
}
