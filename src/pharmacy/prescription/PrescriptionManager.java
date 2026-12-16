package pharmacy.prescription;

import pharmacy.auth.ActivityLog;
import pharmacy.auth.RoleAccess;
import pharmacy.auth.Session;
import pharmacy.db.Database;
import pharmacy.error.AccessDeniedException;
import pharmacy.error.DuplicatePrescriptionException;
import pharmacy.error.InvalidInputException;
import pharmacy.error.InvalidPrescriptionStateException;
import pharmacy.model.Customer;
import pharmacy.model.Medicine;
import pharmacy.model.MedicineCategory;
import pharmacy.model.Prescription;
import pharmacy.model.PrescriptionItem;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;

// Handles prescription creation, verification workflow, customer history, and file export (Member 4).
public class PrescriptionManager implements PrescriptionOperations {

    private static final String EXPORT_FOLDER = "exports";
    private static final DateTimeFormatter FILE_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
    private static final DateTimeFormatter DISPLAY_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    // Creates a new prescription along with its medicine items using a JDBC transaction
    @Override
    public Prescription addPrescription(String prescriptionNo, int customerId, String doctorName, String doctorLicense,
                                        String prescriptionType, String rawIssueDate, String rawExpiryDate,
                                        String diagnosis, ArrayList<PrescriptionItem> items)
            throws AccessDeniedException, InvalidInputException, DuplicatePrescriptionException, SQLException {

        Session.requireAccess(RoleAccess.PRESCRIPTIONS);

        // Validate inputs
        if (customerId <= 0) {
            throw new InvalidInputException("Please select a customer for this prescription.");
        }
        String cleanRxNo = PrescriptionCheck.checkPrescriptionNo(prescriptionNo);
        String cleanDoctor = PrescriptionCheck.checkDoctorName(doctorName);
        String cleanType = "CONTROLLED".equalsIgnoreCase(prescriptionType) ? "CONTROLLED" : "REGULAR";
        String cleanLicense = PrescriptionCheck.checkDoctorLicense(doctorLicense, cleanType);
        LocalDate issueDate = PrescriptionCheck.checkRequiredDate(rawIssueDate, "Issue Date");
        LocalDate expiryDate = PrescriptionCheck.checkRequiredDate(rawExpiryDate, "Expiry Date");
        PrescriptionCheck.checkPrescriptionDates(issueDate, expiryDate);
        String cleanDiagnosis = PrescriptionCheck.checkOptionalText(diagnosis, "Diagnosis", 200);

        if (items == null || items.isEmpty()) {
            throw new InvalidInputException("Please add at least one prescribed medicine to the prescription.");
        }

        // Check duplicate prescription number
        if (prescriptionNoExists(cleanRxNo)) {
            throw new DuplicatePrescriptionException(
                    "Prescription number '" + cleanRxNo + "' already exists in the system.");
        }

        String currentUsername = Session.getCurrentUser().getUsername();
        Connection conn = null;
        PreparedStatement psRx = null;
        PreparedStatement psItem = null;
        ResultSet rs = null;

        try {
            conn = Database.getConnection();
            // Start transaction so prescription header and items save together
            conn.setAutoCommit(false);

            String insertRx = "INSERT INTO prescriptions (prescription_no, customer_id, doctor_name, doctor_license, "
                    + "prescription_type, issue_date, expiry_date, diagnosis, status, created_by) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'PENDING', ?)";

            psRx = conn.prepareStatement(insertRx, Statement.RETURN_GENERATED_KEYS);
            psRx.setString(1, cleanRxNo);
            psRx.setInt(2, customerId);
            psRx.setString(3, cleanDoctor);
            psRx.setString(4, cleanLicense.isEmpty() ? null : cleanLicense);
            psRx.setString(5, cleanType);
            psRx.setDate(6, Date.valueOf(issueDate));
            psRx.setDate(7, Date.valueOf(expiryDate));
            psRx.setString(8, cleanDiagnosis.isEmpty() ? null : cleanDiagnosis);
            psRx.setString(9, currentUsername);
            psRx.executeUpdate();

            int newRxId = 0;
            rs = psRx.getGeneratedKeys();
            if (rs.next()) {
                newRxId = rs.getInt(1);
            }

            // Insert each medicine item for this prescription
            String insertItem = "INSERT INTO prescription_items "
                    + "(prescription_id, medicine_id, medicine_name, dosage, duration_days, quantity) "
                    + "VALUES (?, ?, ?, ?, ?, ?)";
            psItem = conn.prepareStatement(insertItem);

            for (int i = 0; i < items.size(); i++) {
                PrescriptionItem item = items.get(i);
                psItem.setInt(1, newRxId);
                psItem.setInt(2, item.getMedicineId());
                psItem.setString(3, item.getMedicineName());
                psItem.setString(4, item.getDosage());
                psItem.setInt(5, item.getDurationDays());
                psItem.setInt(6, item.getQuantity());
                psItem.executeUpdate();
            }

            conn.commit();

            ActivityLog.record(currentUsername,
                    "Created " + cleanType + " prescription " + cleanRxNo + " (" + items.size() + " items)");

            return getPrescriptionById(newRxId);
        } catch (SQLException e) {
            if (conn != null) {
                try {
                    conn.rollback();
                } catch (SQLException ignored) {
                }
            }
            throw e;
        } finally {
            if (psItem != null) {
                try {
                    psItem.close();
                } catch (SQLException ignored) {
                }
            }
            Database.close(conn, psRx, rs);
        }
    }

    @Override
    public ArrayList<Prescription> getAllPrescriptions() throws AccessDeniedException, SQLException {
        return findPrescriptions("", "ALL", "ALL");
    }

    // Method Overloading 1: search prescriptions by keyword only
    @Override
    public ArrayList<Prescription> findPrescriptions(String keyword) throws AccessDeniedException, SQLException {
        return findPrescriptions(keyword, "ALL", "ALL");
    }

    // Method Overloading 2: search prescriptions by keyword, status, and type
    @Override
    public ArrayList<Prescription> findPrescriptions(String keyword, String statusFilter, String typeFilter)
            throws AccessDeniedException, SQLException {

        Session.requireAccess(RoleAccess.PRESCRIPTIONS);

        ArrayList<Prescription> list = new ArrayList<Prescription>();
        String search = PrescriptionCheck.cleanText(keyword);

        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;

        try {
            conn = Database.getConnection();
            String sql = "SELECT p.*, c.full_name AS customer_name, c.allergies AS customer_allergies "
                    + "FROM prescriptions p "
                    + "JOIN customers c ON p.customer_id = c.customer_id "
                    + "WHERE 1=1";
            ArrayList<Object> params = new ArrayList<Object>();

            if (!search.isEmpty()) {
                sql = sql + " AND (p.prescription_no LIKE ? OR c.full_name LIKE ? OR p.doctor_name LIKE ? OR p.diagnosis LIKE ?)";
                String pattern = "%" + search + "%";
                params.add(pattern);
                params.add(pattern);
                params.add(pattern);
                params.add(pattern);
            }

            if (statusFilter != null && !"ALL".equalsIgnoreCase(statusFilter)) {
                if ("EXPIRED".equalsIgnoreCase(statusFilter)) {
                    sql = sql + " AND p.expiry_date < CURDATE()";
                } else {
                    sql = sql + " AND p.status = ?";
                    params.add(statusFilter.toUpperCase());
                }
            }

            if (typeFilter != null && !"ALL".equalsIgnoreCase(typeFilter)) {
                sql = sql + " AND p.prescription_type = ?";
                params.add(typeFilter.toUpperCase());
            }

            sql = sql + " ORDER BY p.created_at DESC, p.prescription_id DESC";

            ps = conn.prepareStatement(sql);
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }

            rs = ps.executeQuery();
            while (rs.next()) {
                Prescription p = readPrescriptionFromRow(rs);
                p.setItems(loadItemsForPrescription(conn, p.getPrescriptionId()));
                list.add(p);
            }

            return list;
        } finally {
            Database.close(conn, ps, rs);
        }
    }

    // Loads full prescription history for one specific customer
    @Override
    public ArrayList<Prescription> getPrescriptionsByCustomer(int customerId)
            throws AccessDeniedException, SQLException {

        Session.requireAccess(RoleAccess.PRESCRIPTIONS);

        ArrayList<Prescription> list = new ArrayList<Prescription>();
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;

        try {
            conn = Database.getConnection();
            String sql = "SELECT p.*, c.full_name AS customer_name, c.allergies AS customer_allergies "
                    + "FROM prescriptions p "
                    + "JOIN customers c ON p.customer_id = c.customer_id "
                    + "WHERE p.customer_id = ? "
                    + "ORDER BY p.issue_date DESC, p.prescription_id DESC";
            ps = conn.prepareStatement(sql);
            ps.setInt(1, customerId);
            rs = ps.executeQuery();

            while (rs.next()) {
                Prescription p = readPrescriptionFromRow(rs);
                p.setItems(loadItemsForPrescription(conn, p.getPrescriptionId()));
                list.add(p);
            }

            return list;
        } finally {
            Database.close(conn, ps, rs);
        }
    }

    // Loads one prescription (with all its prescribed medicines) by ID
    @Override
    public Prescription getPrescriptionById(int prescriptionId) throws AccessDeniedException, SQLException {
        Session.requireAccess(RoleAccess.PRESCRIPTIONS);

        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;

        try {
            conn = Database.getConnection();
            String sql = "SELECT p.*, c.full_name AS customer_name, c.allergies AS customer_allergies "
                    + "FROM prescriptions p "
                    + "JOIN customers c ON p.customer_id = c.customer_id "
                    + "WHERE p.prescription_id = ?";
            ps = conn.prepareStatement(sql);
            ps.setInt(1, prescriptionId);
            rs = ps.executeQuery();

            if (rs.next()) {
                Prescription p = readPrescriptionFromRow(rs);
                p.setItems(loadItemsForPrescription(conn, p.getPrescriptionId()));
                return p;
            }
            return null;
        } finally {
            Database.close(conn, ps, rs);
        }
    }

    // Pharmacist / Admin verifies a PENDING prescription after checking business rules
    @Override
    public void verifyPrescription(int prescriptionId, String notes)
            throws AccessDeniedException, InvalidInputException, InvalidPrescriptionStateException, SQLException {

        Session.requireAccess(RoleAccess.PRESCRIPTIONS);

        Prescription p = getPrescriptionById(prescriptionId);
        if (p == null) {
            throw new InvalidInputException("Selected prescription could not be found.");
        }

        // Business rule 1: Only PENDING prescriptions can be verified
        if (!"PENDING".equalsIgnoreCase(p.getStatus())) {
            throw new InvalidPrescriptionStateException(
                    "Only PENDING prescriptions can be verified. Current status is: " + p.getStatus());
        }

        // Business rule 2: Expired prescriptions cannot be verified
        if (p.isExpired()) {
            throw new InvalidPrescriptionStateException(
                    "Cannot verify prescription " + p.getPrescriptionNo()
                            + " because it expired on " + p.getExpiryDate() + ".");
        }

        // Business rule 3: Controlled prescriptions must have a doctor SLMC license
        if ("CONTROLLED".equalsIgnoreCase(p.getPrescriptionType())
                && PrescriptionCheck.cleanText(p.getDoctorLicense()).isEmpty()) {
            throw new InvalidPrescriptionStateException(
                    "Controlled prescriptions must have a valid Doctor SLMC license before verification.");
        }

        // Business rule 4: Prescription must have at least one medicine item
        if (p.getItems().isEmpty()) {
            throw new InvalidPrescriptionStateException(
                    "Cannot verify a prescription that has no prescribed medicines.");
        }

        String cleanNotes = PrescriptionCheck.checkVerificationNotes(notes, false);
        if (cleanNotes.isEmpty()) {
            cleanNotes = "Verified by pharmacist";
        }
        String verifiedBy = Session.getCurrentUser().getUsername();

        Connection conn = null;
        PreparedStatement ps = null;

        try {
            conn = Database.getConnection();
            String sql = "UPDATE prescriptions SET status = 'VERIFIED', verified_by = ?, "
                    + "verified_at = NOW(), verification_notes = ? WHERE prescription_id = ?";
            ps = conn.prepareStatement(sql);
            ps.setString(1, verifiedBy);
            ps.setString(2, cleanNotes);
            ps.setInt(3, prescriptionId);
            ps.executeUpdate();

            ActivityLog.record(verifiedBy, "Verified prescription " + p.getPrescriptionNo());
        } finally {
            Database.close(conn, ps, null);
        }
    }

    // Pharmacist / Admin rejects a PENDING prescription with a mandatory reason
    @Override
    public void rejectPrescription(int prescriptionId, String reason)
            throws AccessDeniedException, InvalidInputException, InvalidPrescriptionStateException, SQLException {

        Session.requireAccess(RoleAccess.PRESCRIPTIONS);

        Prescription p = getPrescriptionById(prescriptionId);
        if (p == null) {
            throw new InvalidInputException("Selected prescription could not be found.");
        }

        if (!"PENDING".equalsIgnoreCase(p.getStatus())) {
            throw new InvalidPrescriptionStateException(
                    "Only PENDING prescriptions can be rejected. Current status is: " + p.getStatus());
        }

        String cleanReason = PrescriptionCheck.checkVerificationNotes(reason, true);
        String verifiedBy = Session.getCurrentUser().getUsername();

        Connection conn = null;
        PreparedStatement ps = null;

        try {
            conn = Database.getConnection();
            String sql = "UPDATE prescriptions SET status = 'REJECTED', verified_by = ?, "
                    + "verified_at = NOW(), verification_notes = ? WHERE prescription_id = ?";
            ps = conn.prepareStatement(sql);
            ps.setString(1, verifiedBy);
            ps.setString(2, cleanReason);
            ps.setInt(3, prescriptionId);
            ps.executeUpdate();

            ActivityLog.record(verifiedBy,
                    "Rejected prescription " + p.getPrescriptionNo() + " - " + cleanReason);
        } finally {
            Database.close(conn, ps, null);
        }
    }

    // Marks a VERIFIED prescription as DISPENSED
    @Override
    public void markDispensed(int prescriptionId)
            throws AccessDeniedException, InvalidPrescriptionStateException, SQLException {

        Session.requireAccess(RoleAccess.PRESCRIPTIONS);

        Prescription p = getPrescriptionById(prescriptionId);
        if (p == null) {
            throw new InvalidPrescriptionStateException("Selected prescription could not be found.");
        }

        if (!"VERIFIED".equalsIgnoreCase(p.getStatus())) {
            throw new InvalidPrescriptionStateException(
                    "Only VERIFIED prescriptions can be marked as dispensed. Current status is: " + p.getStatus());
        }

        if (p.isExpired()) {
            throw new InvalidPrescriptionStateException(
                    "Cannot dispense prescription " + p.getPrescriptionNo()
                            + " because it expired on " + p.getExpiryDate() + ".");
        }

        Connection conn = null;
        PreparedStatement ps = null;

        try {
            conn = Database.getConnection();
            String sql = "UPDATE prescriptions SET status = 'DISPENSED' WHERE prescription_id = ?";
            ps = conn.prepareStatement(sql);
            ps.setInt(1, prescriptionId);
            ps.executeUpdate();

            ActivityLog.record(Session.getCurrentUser().getUsername(),
                    "Marked prescription " + p.getPrescriptionNo() + " as DISPENSED");
        } finally {
            Database.close(conn, ps, null);
        }
    }

    // Deletes a prescription only if it is still PENDING or REJECTED
    @Override
    public void deletePrescription(int prescriptionId)
            throws AccessDeniedException, InvalidPrescriptionStateException, SQLException {

        Session.requireAccess(RoleAccess.PRESCRIPTIONS);

        Prescription p = getPrescriptionById(prescriptionId);
        if (p == null) {
            throw new InvalidPrescriptionStateException("Selected prescription could not be found.");
        }

        if ("VERIFIED".equalsIgnoreCase(p.getStatus()) || "DISPENSED".equalsIgnoreCase(p.getStatus())) {
            throw new InvalidPrescriptionStateException(
                    "Verified or Dispensed prescriptions cannot be deleted for medical audit history.");
        }

        Connection conn = null;
        PreparedStatement ps = null;

        try {
            conn = Database.getConnection();
            String sql = "DELETE FROM prescriptions WHERE prescription_id = ?";
            ps = conn.prepareStatement(sql);
            ps.setInt(1, prescriptionId);
            ps.executeUpdate();

            ActivityLog.record(Session.getCurrentUser().getUsername(),
                    "Deleted prescription " + p.getPrescriptionNo());
        } finally {
            Database.close(conn, ps, null);
        }
    }

    // Counts prescriptions grouped by status using HashMap<String, Integer>
    @Override
    public HashMap<String, Integer> countPrescriptionsByStatus() throws AccessDeniedException, SQLException {
        Session.requireAccess(RoleAccess.PRESCRIPTIONS);

        HashMap<String, Integer> counts = new HashMap<String, Integer>();
        counts.put("PENDING", 0);
        counts.put("VERIFIED", 0);
        counts.put("DISPENSED", 0);
        counts.put("REJECTED", 0);

        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;

        try {
            conn = Database.getConnection();
            String sql = "SELECT status, COUNT(*) AS total FROM prescriptions GROUP BY status";
            ps = conn.prepareStatement(sql);
            rs = ps.executeQuery();

            while (rs.next()) {
                String status = rs.getString("status");
                int total = rs.getInt("total");
                counts.put(status, total);
            }
            return counts;
        } finally {
            Database.close(conn, ps, rs);
        }
    }

    // Exports a single prescription slip to a text file inside exports/ (File Handling)
    @Override
    public String exportPrescriptionSlip(int prescriptionId)
            throws AccessDeniedException, InvalidInputException, SQLException, IOException {

        Session.requireAccess(RoleAccess.PRESCRIPTIONS);

        Prescription p = getPrescriptionById(prescriptionId);
        if (p == null) {
            throw new InvalidInputException("Please select a prescription to export.");
        }

        File folder = new File(EXPORT_FOLDER);
        if (!folder.exists()) {
            folder.mkdirs();
        }

        String timeStamp = LocalDateTime.now().format(FILE_TIME_FORMAT);
        String fileName = "prescription_" + p.getPrescriptionNo() + "_" + timeStamp + ".txt";
        File outFile = new File(folder, fileName);

        BufferedWriter writer = null;
        try {
            writer = new BufferedWriter(new FileWriter(outFile));
            writer.write("============================================================");
            writer.newLine();
            writer.write("          PHARMACY MANAGEMENT SYSTEM - PRESCRIPTION         ");
            writer.newLine();
            writer.write("============================================================");
            writer.newLine();
            writer.write("Prescription No : " + p.getPrescriptionNo());
            writer.newLine();
            writer.write("Type            : " + p.getPrescriptionType());
            writer.newLine();
            writer.write("Status          : " + p.getStatus());
            writer.newLine();
            writer.write("Refill Allowed  : " + (p.isRefillAllowed() ? "Yes" : "No"));
            writer.newLine();
            writer.write("Customer Name   : " + p.getCustomerName());
            writer.newLine();
            writer.write("Known Allergies : " + p.getCustomerAllergies());
            writer.newLine();
            writer.write("Doctor Name     : " + p.getDoctorName());
            writer.newLine();
            writer.write("Doctor License  : " + (p.getDoctorLicense().isEmpty() ? "N/A" : p.getDoctorLicense()));
            writer.newLine();
            writer.write("Issue Date      : " + p.getIssueDate());
            writer.newLine();
            writer.write("Expiry Date     : " + p.getExpiryDate() + (p.isExpired() ? " (EXPIRED)" : ""));
            writer.newLine();
            writer.write("Diagnosis       : " + (p.getDiagnosis().isEmpty() ? "N/A" : p.getDiagnosis()));
            writer.newLine();
            writer.write("Verification    : " + (p.getVerifiedBy().isEmpty() ? "Not verified yet" : p.getVerifiedBy()));
            writer.newLine();
            if (p.getVerifiedAt() != null) {
                writer.write("Verified At     : " + p.getVerifiedAt().format(DISPLAY_TIME_FORMAT));
                writer.newLine();
            }
            if (!p.getVerificationNotes().isEmpty()) {
                writer.write("Verify Notes    : " + p.getVerificationNotes());
                writer.newLine();
            }
            writer.write("Rule Applied    : " + p.getVerificationRule());
            writer.newLine();
            writer.write("------------------------------------------------------------");
            writer.newLine();
            writer.write("Prescribed Medicines:");
            writer.newLine();

            ArrayList<PrescriptionItem> items = p.getItems();
            for (int i = 0; i < items.size(); i++) {
                PrescriptionItem item = items.get(i);
                writer.write("  " + (i + 1) + ". " + item.getMedicineName()
                        + " | Dosage: " + item.getDosage()
                        + " | Days: " + item.getDurationDays()
                        + " | Qty: " + item.getQuantity());
                writer.newLine();
            }
            writer.write("============================================================");
            writer.newLine();
            writer.write("Exported on: " + LocalDateTime.now().format(DISPLAY_TIME_FORMAT));
            writer.newLine();
        } finally {
            if (writer != null) {
                try {
                    writer.close();
                } catch (IOException ignored) {
                }
            }
        }

        ActivityLog.record(Session.getCurrentUser().getUsername(),
                "Exported prescription slip: " + outFile.getPath());
        return outFile.getPath();
    }

    // Exports a customer's complete prescription history to a text file inside exports/
    @Override
    public String exportCustomerHistory(Customer customer)
            throws AccessDeniedException, InvalidInputException, SQLException, IOException {

        Session.requireAccess(RoleAccess.PRESCRIPTIONS);

        if (customer == null) {
            throw new InvalidInputException("Please select a customer to export history.");
        }

        ArrayList<Prescription> history = getPrescriptionsByCustomer(customer.getCustomerId());

        File folder = new File(EXPORT_FOLDER);
        if (!folder.exists()) {
            folder.mkdirs();
        }

        String safeName = customer.getFullName().replaceAll("[^A-Za-z0-9]", "_");
        String timeStamp = LocalDateTime.now().format(FILE_TIME_FORMAT);
        File outFile = new File(folder, "customer_history_" + safeName + "_" + timeStamp + ".txt");

        BufferedWriter writer = null;
        try {
            writer = new BufferedWriter(new FileWriter(outFile));
            writer.write("============================================================");
            writer.newLine();
            writer.write("          CUSTOMER PRESCRIPTION HISTORY REPORT              ");
            writer.newLine();
            writer.write("============================================================");
            writer.newLine();
            writer.write("Customer Name : " + customer.getFullName());
            writer.newLine();
            writer.write("Phone / NIC   : " + customer.getPhone() + " / " + customer.getNic());
            writer.newLine();
            writer.write("Allergies     : " + customer.getAllergies());
            writer.newLine();
            writer.write("Total Records : " + history.size());
            writer.newLine();
            writer.write("------------------------------------------------------------");
            writer.newLine();

            if (history.isEmpty()) {
                writer.write("No prescriptions found for this customer.");
                writer.newLine();
            } else {
                for (int i = 0; i < history.size(); i++) {
                    Prescription p = history.get(i);
                    writer.write((i + 1) + ") " + p.getPrescriptionNo()
                            + " [" + p.getPrescriptionType() + "] - Status: " + p.getStatus());
                    writer.newLine();
                    writer.write("   Doctor: " + p.getDoctorName()
                            + " | Issue: " + p.getIssueDate()
                            + " | Expiry: " + p.getExpiryDate());
                    writer.newLine();
                    if (!p.getDiagnosis().isEmpty()) {
                        writer.write("   Diagnosis: " + p.getDiagnosis());
                        writer.newLine();
                    }
                    if (!p.getVerificationNotes().isEmpty()) {
                        writer.write("   Notes: " + p.getVerificationNotes() + " (by " + p.getVerifiedBy() + ")");
                        writer.newLine();
                    }
                    ArrayList<PrescriptionItem> items = p.getItems();
                    for (int j = 0; j < items.size(); j++) {
                        PrescriptionItem item = items.get(j);
                        writer.write("     - " + item.getMedicineName() + " | "
                                + item.getDosage() + " | Qty: " + item.getQuantity());
                        writer.newLine();
                    }
                    writer.newLine();
                }
            }

            writer.write("============================================================");
            writer.newLine();
            writer.write("Generated on: " + LocalDateTime.now().format(DISPLAY_TIME_FORMAT));
            writer.newLine();
        } finally {
            if (writer != null) {
                try {
                    writer.close();
                } catch (IOException ignored) {
                }
            }
        }

        ActivityLog.record(Session.getCurrentUser().getUsername(),
                "Exported prescription history for " + customer.getFullName());
        return outFile.getPath();
    }

    // Loads active medicines from the medicines table so the user can choose them when adding a prescription
    public ArrayList<Medicine> getActiveMedicines() throws AccessDeniedException, SQLException {
        Session.requireAccess(RoleAccess.PRESCRIPTIONS);

        ArrayList<Medicine> list = new ArrayList<Medicine>();
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;

        try {
            conn = Database.getConnection();
            String sql = "SELECT medicine_id, medicine_code, name, strength, category, manufacturer, "
                    + "selling_price, reorder_level, prescription_required, active, created_at "
                    + "FROM medicines WHERE active = 1 ORDER BY name ASC";
            ps = conn.prepareStatement(sql);
            rs = ps.executeQuery();

            while (rs.next()) {
                Timestamp ts = rs.getTimestamp("created_at");
                LocalDateTime createdAt = (ts != null) ? ts.toLocalDateTime() : LocalDateTime.now();

                Medicine med = new Medicine(
                        rs.getInt("medicine_id"),
                        rs.getString("medicine_code"),
                        rs.getString("name"),
                        rs.getString("strength"),
                        MedicineCategory.fromText(rs.getString("category")),
                        rs.getString("manufacturer"),
                        rs.getDouble("selling_price"),
                        rs.getInt("reorder_level"),
                        rs.getBoolean("prescription_required"),
                        rs.getBoolean("active"),
                        createdAt
                );
                list.add(med);
            }
            return list;
        } finally {
            Database.close(conn, ps, rs);
        }
    }

    // Generates a suggested next prescription number like RX-2026-109
    public String generateNextPrescriptionNo() throws SQLException {
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;

        try {
            conn = Database.getConnection();
            String sql = "SELECT COUNT(*) FROM prescriptions";
            ps = conn.prepareStatement(sql);
            rs = ps.executeQuery();
            int count = 0;
            if (rs.next()) {
                count = rs.getInt(1);
            }
            int year = LocalDate.now().getYear();
            int nextNum = 101 + count;
            String candidate = "RX-" + year + "-" + nextNum;
            while (prescriptionNoExists(candidate)) {
                nextNum++;
                candidate = "RX-" + year + "-" + nextNum;
            }
            return candidate;
        } finally {
            Database.close(conn, ps, rs);
        }
    }

    // Helper: checks if prescription_no already exists
    private boolean prescriptionNoExists(String rxNo) throws SQLException {
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;

        try {
            conn = Database.getConnection();
            String sql = "SELECT COUNT(*) FROM prescriptions WHERE prescription_no = ?";
            ps = conn.prepareStatement(sql);
            ps.setString(1, rxNo);
            rs = ps.executeQuery();
            if (rs.next()) {
                return rs.getInt(1) > 0;
            }
            return false;
        } finally {
            Database.close(conn, ps, rs);
        }
    }

    // Helper: loads all medicine items belonging to one prescription
    private ArrayList<PrescriptionItem> loadItemsForPrescription(Connection conn, int prescriptionId)
            throws SQLException {

        ArrayList<PrescriptionItem> items = new ArrayList<PrescriptionItem>();
        PreparedStatement ps = null;
        ResultSet rs = null;

        try {
            String sql = "SELECT * FROM prescription_items WHERE prescription_id = ? ORDER BY item_id ASC";
            ps = conn.prepareStatement(sql);
            ps.setInt(1, prescriptionId);
            rs = ps.executeQuery();

            while (rs.next()) {
                PrescriptionItem item = new PrescriptionItem(
                        rs.getInt("item_id"),
                        rs.getInt("prescription_id"),
                        rs.getInt("medicine_id"),
                        rs.getString("medicine_name"),
                        rs.getString("dosage"),
                        rs.getInt("duration_days"),
                        rs.getInt("quantity")
                );
                items.add(item);
            }
            return items;
        } finally {
            if (rs != null) {
                try {
                    rs.close();
                } catch (SQLException ignored) {
                }
            }
            if (ps != null) {
                try {
                    ps.close();
                } catch (SQLException ignored) {
                }
            }
        }
    }

    // Helper: builds a RegularPrescription or ControlledPrescription object from a ResultSet row
    private Prescription readPrescriptionFromRow(ResultSet rs) throws SQLException {
        int id = rs.getInt("prescription_id");
        String rxNo = rs.getString("prescription_no");
        int customerId = rs.getInt("customer_id");
        String customerName = rs.getString("customer_name");
        String customerAllergies = rs.getString("customer_allergies");
        String doctorName = rs.getString("doctor_name");
        String doctorLicense = rs.getString("doctor_license");
        String type = rs.getString("prescription_type");
        LocalDate issueDate = rs.getDate("issue_date").toLocalDate();
        LocalDate expiryDate = rs.getDate("expiry_date").toLocalDate();
        String diagnosis = rs.getString("diagnosis");
        String status = rs.getString("status");
        String verifiedBy = rs.getString("verified_by");
        Timestamp verifiedTs = rs.getTimestamp("verified_at");
        LocalDateTime verifiedAt = (verifiedTs != null) ? verifiedTs.toLocalDateTime() : null;
        String verificationNotes = rs.getString("verification_notes");
        String createdBy = rs.getString("created_by");
        Timestamp createdTs = rs.getTimestamp("created_at");
        LocalDateTime createdAt = (createdTs != null) ? createdTs.toLocalDateTime() : LocalDateTime.now();

        return Prescription.createByType(
                type,
                id,
                rxNo,
                customerId,
                customerName == null ? "" : customerName,
                customerAllergies == null ? "None" : customerAllergies,
                doctorName,
                doctorLicense == null ? "" : doctorLicense,
                issueDate,
                expiryDate,
                diagnosis == null ? "" : diagnosis,
                status,
                verifiedBy == null ? "" : verifiedBy,
                verifiedAt,
                verificationNotes == null ? "" : verificationNotes,
                createdBy == null ? "" : createdBy,
                createdAt
        );
    }
}
