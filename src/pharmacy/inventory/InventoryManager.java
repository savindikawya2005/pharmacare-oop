package pharmacy.inventory;

import pharmacy.auth.ActivityLog;
import pharmacy.auth.RoleAccess;
import pharmacy.auth.Session;
import pharmacy.db.Database;
import pharmacy.error.AccessDeniedException;
import pharmacy.error.DuplicateMedicineException;
import pharmacy.error.ExpiredBatchException;
import pharmacy.error.InsufficientStockException;
import pharmacy.error.InvalidInputException;
import pharmacy.model.ExpiryAlert;
import pharmacy.model.LowStockAlert;
import pharmacy.model.Medicine;
import pharmacy.model.MedicineBatch;
import pharmacy.model.MedicineCategory;
import pharmacy.model.StockAdjustment;
import pharmacy.model.StockAlert;
import pharmacy.model.User;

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

// Manages medicines, batches, saleable stock checks, controlled adjustments, and stock alerts.
public class InventoryManager implements StockOperations {

    private static final String EXPORT_FOLDER = "exports";
    private static final DateTimeFormatter FILE_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
    private static final DateTimeFormatter DISPLAY_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    // --- Medicine CRUD ---

    public void addMedicine(String code, String name, String strength, MedicineCategory category,
                            String manufacturer, String rawPrice, String rawReorder, boolean rxRequired)
            throws AccessDeniedException, InvalidInputException, DuplicateMedicineException, SQLException {

        requireEditorAccess();

        String cleanCode = InventoryCheck.checkMedicineCode(code);
        String cleanName = InventoryCheck.checkMedicineName(name);
        String cleanStrength = InventoryCheck.checkStrength(strength);
        String cleanMfg = InventoryCheck.checkManufacturer(manufacturer);
        double price = InventoryCheck.checkSellingPrice(rawPrice);
        int reorder = InventoryCheck.checkReorderLevel(rawReorder);
        MedicineCategory safeCategory = category != null ? category : MedicineCategory.OTHER;

        Connection conn = null;
        PreparedStatement stmt = null;

        try {
            conn = Database.getConnection();
            if (isMedicineCodeTaken(conn, cleanCode, 0)) {
                throw new DuplicateMedicineException("A medicine with code " + cleanCode + " already exists.");
            }

            String sql = "INSERT INTO medicines "
                    + "(medicine_code, name, strength, category, manufacturer, selling_price, "
                    + "reorder_level, prescription_required, active, created_at) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, 1, ?)";
            stmt = conn.prepareStatement(sql);
            stmt.setString(1, cleanCode);
            stmt.setString(2, cleanName);
            stmt.setString(3, cleanStrength);
            stmt.setString(4, safeCategory.name());
            stmt.setString(5, cleanMfg);
            stmt.setDouble(6, price);
            stmt.setInt(7, reorder);
            stmt.setBoolean(8, rxRequired);
            stmt.setTimestamp(9, Timestamp.valueOf(LocalDateTime.now()));
            stmt.executeUpdate();

            ActivityLog.record(currentUsername(), "Added medicine " + cleanCode + " (" + cleanName + ")");
        } finally {
            Database.close(conn, stmt, null);
        }
    }

    public void updateMedicine(int medicineId, String code, String name, String strength,
                               MedicineCategory category, String manufacturer, String rawPrice,
                               String rawReorder, boolean rxRequired)
            throws AccessDeniedException, InvalidInputException, DuplicateMedicineException, SQLException {

        requireEditorAccess();

        String cleanCode = InventoryCheck.checkMedicineCode(code);
        String cleanName = InventoryCheck.checkMedicineName(name);
        String cleanStrength = InventoryCheck.checkStrength(strength);
        String cleanMfg = InventoryCheck.checkManufacturer(manufacturer);
        double price = InventoryCheck.checkSellingPrice(rawPrice);
        int reorder = InventoryCheck.checkReorderLevel(rawReorder);
        MedicineCategory safeCategory = category != null ? category : MedicineCategory.OTHER;

        Connection conn = null;
        PreparedStatement stmt = null;

        try {
            conn = Database.getConnection();
            if (findMedicineById(conn, medicineId) == null) {
                throw new InvalidInputException("Selected medicine was not found.");
            }
            if (isMedicineCodeTaken(conn, cleanCode, medicineId)) {
                throw new DuplicateMedicineException("Another medicine already uses code " + cleanCode + ".");
            }

            String sql = "UPDATE medicines SET medicine_code = ?, name = ?, strength = ?, category = ?, "
                    + "manufacturer = ?, selling_price = ?, reorder_level = ?, prescription_required = ? "
                    + "WHERE medicine_id = ?";
            stmt = conn.prepareStatement(sql);
            stmt.setString(1, cleanCode);
            stmt.setString(2, cleanName);
            stmt.setString(3, cleanStrength);
            stmt.setString(4, safeCategory.name());
            stmt.setString(5, cleanMfg);
            stmt.setDouble(6, price);
            stmt.setInt(7, reorder);
            stmt.setBoolean(8, rxRequired);
            stmt.setInt(9, medicineId);
            stmt.executeUpdate();

            ActivityLog.record(currentUsername(), "Updated medicine " + cleanCode + " (#" + medicineId + ")");
        } finally {
            Database.close(conn, stmt, null);
        }
    }

    public void setMedicineActive(int medicineId, boolean active)
            throws AccessDeniedException, InvalidInputException, SQLException {

        requireEditorAccess();

        Connection conn = null;
        PreparedStatement stmt = null;

        try {
            conn = Database.getConnection();
            Medicine existing = findMedicineById(conn, medicineId);
            if (existing == null) {
                throw new InvalidInputException("Selected medicine was not found.");
            }

            stmt = conn.prepareStatement("UPDATE medicines SET active = ? WHERE medicine_id = ?");
            stmt.setBoolean(1, active);
            stmt.setInt(2, medicineId);
            stmt.executeUpdate();

            String action = active ? "Activated" : "Deactivated";
            ActivityLog.record(currentUsername(), action + " medicine " + existing.getMedicineCode());
        } finally {
            Database.close(conn, stmt, null);
        }
    }

    public void deleteMedicine(int medicineId)
            throws AccessDeniedException, InvalidInputException, SQLException {

        requireEditorAccess();

        Connection conn = null;
        PreparedStatement stmt = null;

        try {
            conn = Database.getConnection();
            Medicine existing = findMedicineById(conn, medicineId);
            if (existing == null) {
                throw new InvalidInputException("Selected medicine was not found.");
            }
            if (countBatchesForMedicine(conn, medicineId) > 0) {
                throw new InvalidInputException(
                        "Cannot delete a medicine that already has batch records. Deactivate it instead.");
            }

            stmt = conn.prepareStatement("DELETE FROM medicines WHERE medicine_id = ?");
            stmt.setInt(1, medicineId);
            stmt.executeUpdate();

            ActivityLog.record(currentUsername(), "Deleted medicine " + existing.getMedicineCode());
        } finally {
            Database.close(conn, stmt, null);
        }
    }

    public Medicine getMedicineById(int medicineId) throws AccessDeniedException, SQLException {
        Session.requireAccess(RoleAccess.MEDICINES);

        Connection conn = null;
        try {
            conn = Database.getConnection();
            Medicine medicine = findMedicineById(conn, medicineId);
            if (medicine != null) {
                medicine.setBatches(loadBatchesForMedicine(conn, medicineId));
            }
            return medicine;
        } finally {
            Database.close(conn, null, null);
        }
    }

    @Override
    public ArrayList<Medicine> getAllMedicines() throws AccessDeniedException, SQLException {
        Session.requireAccess(RoleAccess.MEDICINES);

        ArrayList<Medicine> list = new ArrayList<>();
        HashMap<Integer, ArrayList<MedicineBatch>> batchesByMed = new HashMap<>();

        Connection conn = null;
        PreparedStatement medStmt = null;
        ResultSet medRs = null;

        try {
            conn = Database.getConnection();

            // Load all batches once and group by medicine_id so each Medicine has its batch list
            for (MedicineBatch batch : loadAllBatches(conn)) {
                batchesByMed.computeIfAbsent(batch.getMedicineId(), k -> new ArrayList<>()).add(batch);
            }

            medStmt = conn.prepareStatement("SELECT * FROM medicines ORDER BY name ASC, medicine_id ASC");
            medRs = medStmt.executeQuery();
            while (medRs.next()) {
                Medicine med = readMedicineRow(medRs);
                med.setBatches(batchesByMed.get(med.getMedicineId()));
                list.add(med);
            }
        } finally {
            Database.close(conn, medStmt, medRs);
        }
        return list;
    }

    // Method overloading #1: keyword search only
    @Override
    public ArrayList<Medicine> findMedicines(String keyword) throws AccessDeniedException, SQLException {
        return findMedicines(keyword, null, "ALL");
    }

    // Method overloading #2: keyword search + category + stock/status filter
    @Override
    public ArrayList<Medicine> findMedicines(String keyword, MedicineCategory category, String statusFilter)
            throws AccessDeniedException, SQLException {

        String query = InventoryCheck.cleanText(keyword).toLowerCase();
        ArrayList<Medicine> all = getAllMedicines();
        ArrayList<Medicine> matches = new ArrayList<>();

        for (Medicine med : all) {
            boolean textOk = query.isEmpty()
                    || med.getMedicineCode().toLowerCase().contains(query)
                    || med.getName().toLowerCase().contains(query)
                    || med.getStrength().toLowerCase().contains(query)
                    || med.getManufacturer().toLowerCase().contains(query);

            boolean categoryOk = category == null || med.getCategory() == category;
            boolean statusOk = matchesMedicineFilter(med, statusFilter);

            if (textOk && categoryOk && statusOk) {
                matches.add(med);
            }
        }
        return matches;
    }

    // Counts medicines per category using a HashMap
    public HashMap<MedicineCategory, Integer> countMedicinesByCategory()
            throws AccessDeniedException, SQLException {

        HashMap<MedicineCategory, Integer> counts = new HashMap<>();
        for (MedicineCategory cat : MedicineCategory.values()) {
            counts.put(cat, 0);
        }
        for (Medicine med : getAllMedicines()) {
            counts.put(med.getCategory(), counts.getOrDefault(med.getCategory(), 0) + 1);
        }
        return counts;
    }

    // --- Batch Management ---

    public void addBatch(int medicineId, String batchNo, String rawExpiryDate, String rawQuantity)
            throws AccessDeniedException, InvalidInputException, DuplicateMedicineException, SQLException {

        requireEditorAccess();

        String cleanBatchNo = InventoryCheck.checkBatchNo(batchNo);
        LocalDate expiryDate = InventoryCheck.checkDate(rawExpiryDate, "Expiry date");
        int quantity = InventoryCheck.checkQuantity(rawQuantity, false);

        Connection conn = null;
        PreparedStatement stmt = null;

        try {
            conn = Database.getConnection();
            Medicine medicine = findMedicineById(conn, medicineId);
            if (medicine == null) {
                throw new InvalidInputException("Selected medicine was not found.");
            }
            if (isBatchNoTaken(conn, medicineId, cleanBatchNo, 0)) {
                throw new DuplicateMedicineException(
                        "Batch " + cleanBatchNo + " already exists for " + medicine.getName() + ".");
            }

            String sql = "INSERT INTO medicine_batches "
                    + "(medicine_id, batch_no, expiry_date, quantity, received_date, active) "
                    + "VALUES (?, ?, ?, ?, ?, 1)";
            stmt = conn.prepareStatement(sql);
            stmt.setInt(1, medicineId);
            stmt.setString(2, cleanBatchNo);
            stmt.setDate(3, Date.valueOf(expiryDate));
            stmt.setInt(4, quantity);
            stmt.setDate(5, Date.valueOf(LocalDate.now()));
            stmt.executeUpdate();

            ActivityLog.record(currentUsername(),
                    "Added batch " + cleanBatchNo + " for " + medicine.getMedicineCode() + " (Qty: " + quantity + ")");
        } finally {
            Database.close(conn, stmt, null);
        }
    }

    // Updates batch number, expiry date, or active status (quantity must be changed via adjustment/sales/receipt)
    public void updateBatchDetails(int batchId, String batchNo, String rawExpiryDate, boolean active)
            throws AccessDeniedException, InvalidInputException, DuplicateMedicineException, SQLException {

        requireEditorAccess();

        String cleanBatchNo = InventoryCheck.checkBatchNo(batchNo);
        LocalDate expiryDate = InventoryCheck.checkDate(rawExpiryDate, "Expiry date");

        Connection conn = null;
        PreparedStatement stmt = null;

        try {
            conn = Database.getConnection();
            MedicineBatch existing = findBatchById(conn, batchId);
            if (existing == null) {
                throw new InvalidInputException("Selected batch was not found.");
            }
            if (isBatchNoTaken(conn, existing.getMedicineId(), cleanBatchNo, batchId)) {
                throw new DuplicateMedicineException("Another batch for this medicine already uses " + cleanBatchNo + ".");
            }

            String sql = "UPDATE medicine_batches SET batch_no = ?, expiry_date = ?, active = ? WHERE batch_id = ?";
            stmt = conn.prepareStatement(sql);
            stmt.setString(1, cleanBatchNo);
            stmt.setDate(2, Date.valueOf(expiryDate));
            stmt.setBoolean(3, active);
            stmt.setInt(4, batchId);
            stmt.executeUpdate();

            ActivityLog.record(currentUsername(),
                    "Updated batch " + cleanBatchNo + " (#" + batchId + ", active=" + active + ")");
        } finally {
            Database.close(conn, stmt, null);
        }
    }

    public ArrayList<MedicineBatch> getBatchesFiltered(Integer medicineId, String expiryFilter, int warningDays)
            throws AccessDeniedException, SQLException {

        Session.requireAccess(RoleAccess.MEDICINES);

        Connection conn = null;
        try {
            conn = Database.getConnection();
            ArrayList<MedicineBatch> all = (medicineId != null && medicineId > 0)
                    ? loadBatchesForMedicine(conn, medicineId)
                    : loadAllBatches(conn);

            ArrayList<MedicineBatch> matches = new ArrayList<>();
            for (MedicineBatch batch : all) {
                if (matchesBatchFilter(batch, expiryFilter, warningDays)) {
                    matches.add(batch);
                }
            }
            return matches;
        } finally {
            Database.close(conn, null, null);
        }
    }

    // --- Controlled Stock Adjustment ---

    public void adjustBatchStock(int batchId, String rawChange, String reason)
            throws AccessDeniedException, InvalidInputException, InsufficientStockException, SQLException {

        requireEditorAccess();

        int change = InventoryCheck.checkAdjustmentChange(rawChange);
        String cleanReason = InventoryCheck.checkAdjustmentReason(reason);

        Connection conn = null;
        PreparedStatement updateStmt = null;
        PreparedStatement logStmt = null;

        try {
            conn = Database.getConnection();
            conn.setAutoCommit(false);

            MedicineBatch batch = findBatchById(conn, batchId);
            if (batch == null) {
                throw new InvalidInputException("Selected batch was not found.");
            }

            int updatedQty = batch.getQuantity() + change;
            if (updatedQty < 0) {
                throw new InsufficientStockException(
                        "Cannot reduce batch " + batch.getBatchNo() + " below 0 (current: " + batch.getQuantity() + ").");
            }

            updateStmt = conn.prepareStatement("UPDATE medicine_batches SET quantity = ? WHERE batch_id = ?");
            updateStmt.setInt(1, updatedQty);
            updateStmt.setInt(2, batchId);
            updateStmt.executeUpdate();

            String adjSql = "INSERT INTO stock_adjustments "
                    + "(batch_id, medicine_id, quantity_change, reason, adjusted_by, adjusted_at) "
                    + "VALUES (?, ?, ?, ?, ?, ?)";
            logStmt = conn.prepareStatement(adjSql);
            logStmt.setInt(1, batchId);
            logStmt.setInt(2, batch.getMedicineId());
            logStmt.setInt(3, change);
            logStmt.setString(4, cleanReason);
            logStmt.setString(5, currentUsername());
            logStmt.setTimestamp(6, Timestamp.valueOf(LocalDateTime.now()));
            logStmt.executeUpdate();

            conn.commit();

            String sign = change > 0 ? "+" + change : String.valueOf(change);
            ActivityLog.record(currentUsername(),
                    "Adjusted batch " + batch.getBatchNo() + " by " + sign + " (" + cleanReason + ")");
        } catch (SQLException | InvalidInputException | InsufficientStockException ex) {
            rollbackQuietly(conn);
            throw ex;
        } finally {
            restoreAutoCommitQuietly(conn);
            Database.close(null, logStmt, null);
            Database.close(conn, updateStmt, null);
        }
    }

    public ArrayList<StockAdjustment> getRecentAdjustments() throws AccessDeniedException, SQLException {
        Session.requireAccess(RoleAccess.MEDICINES);

        ArrayList<StockAdjustment> list = new ArrayList<>();
        Connection conn = null;
        PreparedStatement stmt = null;
        ResultSet rs = null;

        try {
            conn = Database.getConnection();
            String sql = "SELECT sa.*, m.name AS medicine_name, b.batch_no "
                    + "FROM stock_adjustments sa "
                    + "JOIN medicines m ON sa.medicine_id = m.medicine_id "
                    + "JOIN medicine_batches b ON sa.batch_id = b.batch_id "
                    + "ORDER BY sa.adjusted_at DESC, sa.adjustment_id DESC";
            stmt = conn.prepareStatement(sql);
            rs = stmt.executeQuery();

            while (rs.next()) {
                Timestamp ts = rs.getTimestamp("adjusted_at");
                list.add(new StockAdjustment(
                        rs.getInt("adjustment_id"),
                        rs.getInt("batch_id"),
                        rs.getInt("medicine_id"),
                        rs.getString("medicine_name"),
                        rs.getString("batch_no"),
                        rs.getInt("quantity_change"),
                        rs.getString("reason"),
                        rs.getString("adjusted_by"),
                        ts != null ? ts.toLocalDateTime() : LocalDateTime.now()
                ));
            }
        } finally {
            Database.close(conn, stmt, rs);
        }
        return list;
    }

    // --- Shared Integration Operations (Member 3 Sales & Member 5 Purchasing) ---

    @Override
    public int getSaleableStock(int medicineId) throws AccessDeniedException, SQLException {
        Session.requireAccess(RoleAccess.MEDICINES);

        int total = 0;
        for (MedicineBatch batch : getSaleableBatches(medicineId)) {
            total += batch.getQuantity();
        }
        return total;
    }

    @Override
    public ArrayList<MedicineBatch> getSaleableBatches(int medicineId)
            throws AccessDeniedException, SQLException {

        Session.requireAccess(RoleAccess.MEDICINES);

        ArrayList<MedicineBatch> valid = new ArrayList<>();
        Connection conn = null;
        try {
            conn = Database.getConnection();
            for (MedicineBatch batch : loadBatchesForMedicine(conn, medicineId)) {
                if (batch.isSaleable()) {
                    valid.add(batch);
                }
            }
        } finally {
            Database.close(conn, null, null);
        }
        return valid;
    }

    @Override
    public void deductBatchStock(Connection conn, int batchId, int quantity)
            throws AccessDeniedException, InvalidInputException, ExpiredBatchException,
            InsufficientStockException, SQLException {

        Session.requireAccess(RoleAccess.BILLING);

        if (quantity <= 0) {
            throw new InvalidInputException("Sale quantity must be greater than 0.");
        }

        MedicineBatch batch = findBatchById(conn, batchId);
        if (batch == null || !batch.isActive()) {
            throw new InvalidInputException("Selected medicine batch is unavailable.");
        }
        if (batch.isExpired()) {
            throw new ExpiredBatchException(
                    "Batch " + batch.getBatchNo() + " expired on " + batch.getExpiryDate() + " and cannot be sold.");
        }
        if (batch.getQuantity() < quantity) {
            throw new InsufficientStockException(
                    "Only " + batch.getQuantity() + " unit(s) available in batch " + batch.getBatchNo() + ".");
        }

        PreparedStatement stmt = null;
        try {
            stmt = conn.prepareStatement("UPDATE medicine_batches SET quantity = quantity - ? WHERE batch_id = ?");
            stmt.setInt(1, quantity);
            stmt.setInt(2, batchId);
            stmt.executeUpdate();
        } finally {
            Database.close(null, stmt, null);
        }
    }

    @Override
    public HashMap<Integer, Integer> deductStockFefo(Connection conn, int medicineId, int quantity)
            throws AccessDeniedException, InvalidInputException, InsufficientStockException, SQLException {

        Session.requireAccess(RoleAccess.BILLING);

        if (quantity <= 0) {
            throw new InvalidInputException("Sale quantity must be greater than 0.");
        }

        ArrayList<MedicineBatch> batches = loadBatchesForMedicine(conn, medicineId);
        ArrayList<MedicineBatch> saleable = new ArrayList<>();
        int totalSaleable = 0;

        for (MedicineBatch batch : batches) {
            if (batch.isSaleable()) {
                saleable.add(batch);
                totalSaleable += batch.getQuantity();
            }
        }

        if (totalSaleable < quantity) {
            throw new InsufficientStockException(
                    "Insufficient non-expired stock. Requested: " + quantity + ", Available: " + totalSaleable);
        }

        HashMap<Integer, Integer> usedBatches = new HashMap<>();
        int remaining = quantity;

        PreparedStatement stmt = null;
        try {
            stmt = conn.prepareStatement("UPDATE medicine_batches SET quantity = quantity - ? WHERE batch_id = ?");
            for (MedicineBatch batch : saleable) {
                if (remaining == 0) {
                    break;
                }
                int take = Math.min(remaining, batch.getQuantity());
                stmt.setInt(1, take);
                stmt.setInt(2, batch.getBatchId());
                stmt.executeUpdate();

                usedBatches.put(batch.getBatchId(), take);
                remaining -= take;
            }
        } finally {
            Database.close(null, stmt, null);
        }

        return usedBatches;
    }

    @Override
    public int receiveBatchStock(Connection conn, int medicineId, String batchNo, LocalDate expiryDate, int quantity)
            throws AccessDeniedException, InvalidInputException, SQLException {

        Session.requireAccess(RoleAccess.SUPPLIERS);

        String cleanBatchNo = InventoryCheck.checkBatchNo(batchNo);
        if (expiryDate == null || expiryDate.isBefore(LocalDate.now())) {
            throw new InvalidInputException("Cannot receive already-expired stock into inventory.");
        }
        if (quantity <= 0) {
            throw new InvalidInputException("Received quantity must be greater than 0.");
        }

        PreparedStatement findStmt = null;
        PreparedStatement writeStmt = null;
        ResultSet rs = null;

        try {
            findStmt = conn.prepareStatement(
                    "SELECT batch_id FROM medicine_batches WHERE medicine_id = ? AND batch_no = ?");
            findStmt.setInt(1, medicineId);
            findStmt.setString(2, cleanBatchNo);
            rs = findStmt.executeQuery();

            if (rs.next()) {
                int existingBatchId = rs.getInt("batch_id");
                writeStmt = conn.prepareStatement(
                        "UPDATE medicine_batches SET quantity = quantity + ?, expiry_date = ?, active = 1 WHERE batch_id = ?");
                writeStmt.setInt(1, quantity);
                writeStmt.setDate(2, Date.valueOf(expiryDate));
                writeStmt.setInt(3, existingBatchId);
                writeStmt.executeUpdate();
                return existingBatchId;
            } else {
                writeStmt = conn.prepareStatement(
                        "INSERT INTO medicine_batches (medicine_id, batch_no, expiry_date, quantity, received_date, active) "
                                + "VALUES (?, ?, ?, ?, ?, 1)",
                        Statement.RETURN_GENERATED_KEYS);
                writeStmt.setInt(1, medicineId);
                writeStmt.setString(2, cleanBatchNo);
                writeStmt.setDate(3, Date.valueOf(expiryDate));
                writeStmt.setInt(4, quantity);
                writeStmt.setDate(5, Date.valueOf(LocalDate.now()));
                writeStmt.executeUpdate();

                ResultSet keys = writeStmt.getGeneratedKeys();
                try {
                    return keys.next() ? keys.getInt(1) : -1;
                } finally {
                    Database.close(null, null, keys);
                }
            }
        } finally {
            Database.close(null, findStmt, rs);
            Database.close(null, writeStmt, null);
        }
    }

    // --- Stock Alerts & File Export ---

    @Override
    public ArrayList<StockAlert> getStockAlerts(int nearExpiryDays) throws AccessDeniedException, SQLException {
        Session.requireAccess(RoleAccess.MEDICINES);

        int days = Math.max(1, nearExpiryDays);
        ArrayList<StockAlert> alerts = new ArrayList<>();

        for (Medicine med : getAllMedicines()) {
            if (!med.isActive()) {
                continue;
            }
            if (med.isLowStock()) {
                alerts.add(new LowStockAlert(med, med.getSaleableStock(), med.getReorderLevel()));
            }
            for (MedicineBatch batch : med.getBatches()) {
                if (batch.isActive() && batch.getQuantity() > 0
                        && (batch.isExpired() || batch.isExpiringSoon(days))) {
                    alerts.add(new ExpiryAlert(med, batch));
                }
            }
        }
        return alerts;
    }

    // Saves current stock alerts to a plain text report inside exports/
    public File exportAlertsToFile(ArrayList<StockAlert> alerts) throws IOException {
        File folder = new File(EXPORT_FOLDER);
        if (!folder.exists()) {
            folder.mkdirs();
        }

        String stamp = LocalDateTime.now().format(FILE_TIME_FORMAT);
        File file = new File(folder, "stock_alerts_" + stamp + ".txt");

        BufferedWriter writer = null;
        try {
            writer = new BufferedWriter(new FileWriter(file));
            writer.write("PHARMACY INVENTORY STOCK ALERTS REPORT");
            writer.newLine();
            writer.write("Generated: " + LocalDateTime.now().format(DISPLAY_TIME_FORMAT)
                    + " | User: " + currentUsername());
            writer.newLine();
            writer.write("======================================================================");
            writer.newLine();

            if (alerts == null || alerts.isEmpty()) {
                writer.write("No low-stock or expiry alerts found.");
                writer.newLine();
            } else {
                for (StockAlert alert : alerts) {
                    writer.write(alert.toString());
                    writer.newLine();
                }
            }
            ActivityLog.record(currentUsername(), "Exported stock alerts to " + file.getPath());
            return file;
        } finally {
            if (writer != null) {
                try {
                    writer.close();
                } catch (IOException ignored) {
                }
            }
        }
    }

    // --- Private helper methods ---

    private void requireEditorAccess() throws AccessDeniedException {
        Session.requireAccess(RoleAccess.MEDICINES);
        User user = Session.getCurrentUser();
        if (!"ADMIN".equalsIgnoreCase(user.getRole()) && !"PHARMACIST".equalsIgnoreCase(user.getRole())) {
            ActivityLog.record(user.getUsername(), "Blocked inventory edit attempt (" + user.getRole() + ")");
            throw new AccessDeniedException(
                    "Only an ADMIN or PHARMACIST can add, edit, or adjust inventory records.");
        }
    }

    private String currentUsername() {
        User user = Session.getCurrentUser();
        return user != null ? user.getUsername() : "system";
    }

    private boolean matchesMedicineFilter(Medicine med, String filter) {
        if (filter == null || filter.equalsIgnoreCase("ALL")) {
            return true;
        }
        if (filter.equalsIgnoreCase("ACTIVE")) {
            return med.isActive();
        }
        if (filter.equalsIgnoreCase("INACTIVE")) {
            return !med.isActive();
        }
        if (filter.equalsIgnoreCase("LOW_STOCK")) {
            return med.isLowStock();
        }
        if (filter.equalsIgnoreCase("OUT_OF_STOCK")) {
            return med.isActive() && med.getSaleableStock() == 0;
        }
        if (filter.equalsIgnoreCase("RX_ONLY")) {
            return med.isPrescriptionRequired();
        }
        return true;
    }

    private boolean matchesBatchFilter(MedicineBatch batch, String filter, int warningDays) {
        if (filter == null || filter.equalsIgnoreCase("ALL")) {
            return true;
        }
        if (filter.equalsIgnoreCase("VALID")) {
            return batch.isActive() && !batch.isExpired() && !batch.isExpiringSoon(warningDays) && batch.getQuantity() > 0;
        }
        if (filter.equalsIgnoreCase("EXPIRING_SOON")) {
            return batch.isActive() && batch.isExpiringSoon(warningDays) && batch.getQuantity() > 0;
        }
        if (filter.equalsIgnoreCase("EXPIRED")) {
            return batch.isActive() && batch.isExpired();
        }
        if (filter.equalsIgnoreCase("INACTIVE")) {
            return !batch.isActive();
        }
        return true;
    }

    private Medicine readMedicineRow(ResultSet rs) throws SQLException {
        Timestamp createdTs = rs.getTimestamp("created_at");
        return new Medicine(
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
                createdTs != null ? createdTs.toLocalDateTime() : null
        );
    }

    private MedicineBatch readBatchRow(ResultSet rs) throws SQLException {
        Date exp = rs.getDate("expiry_date");
        Date rec = rs.getDate("received_date");
        return new MedicineBatch(
                rs.getInt("batch_id"),
                rs.getInt("medicine_id"),
                rs.getString("medicine_code"),
                rs.getString("medicine_name"),
                rs.getString("batch_no"),
                exp != null ? exp.toLocalDate() : LocalDate.now(),
                rs.getInt("quantity"),
                rec != null ? rec.toLocalDate() : LocalDate.now(),
                rs.getBoolean("active")
        );
    }

    private Medicine findMedicineById(Connection conn, int medicineId) throws SQLException {
        PreparedStatement stmt = null;
        ResultSet rs = null;
        try {
            stmt = conn.prepareStatement("SELECT * FROM medicines WHERE medicine_id = ?");
            stmt.setInt(1, medicineId);
            rs = stmt.executeQuery();
            return rs.next() ? readMedicineRow(rs) : null;
        } finally {
            Database.close(null, stmt, rs);
        }
    }

    private MedicineBatch findBatchById(Connection conn, int batchId) throws SQLException {
        PreparedStatement stmt = null;
        ResultSet rs = null;
        try {
            String sql = "SELECT b.*, m.medicine_code, m.name AS medicine_name "
                    + "FROM medicine_batches b "
                    + "JOIN medicines m ON b.medicine_id = m.medicine_id "
                    + "WHERE b.batch_id = ?";
            stmt = conn.prepareStatement(sql);
            stmt.setInt(1, batchId);
            rs = stmt.executeQuery();
            return rs.next() ? readBatchRow(rs) : null;
        } finally {
            Database.close(null, stmt, rs);
        }
    }

    private ArrayList<MedicineBatch> loadAllBatches(Connection conn) throws SQLException {
        ArrayList<MedicineBatch> list = new ArrayList<>();
        PreparedStatement stmt = null;
        ResultSet rs = null;
        try {
            String sql = "SELECT b.*, m.medicine_code, m.name AS medicine_name "
                    + "FROM medicine_batches b "
                    + "JOIN medicines m ON b.medicine_id = m.medicine_id "
                    + "ORDER BY b.expiry_date ASC, b.batch_id ASC";
            stmt = conn.prepareStatement(sql);
            rs = stmt.executeQuery();
            while (rs.next()) {
                list.add(readBatchRow(rs));
            }
        } finally {
            Database.close(null, stmt, rs);
        }
        return list;
    }

    private ArrayList<MedicineBatch> loadBatchesForMedicine(Connection conn, int medicineId) throws SQLException {
        ArrayList<MedicineBatch> list = new ArrayList<>();
        PreparedStatement stmt = null;
        ResultSet rs = null;
        try {
            String sql = "SELECT b.*, m.medicine_code, m.name AS medicine_name "
                    + "FROM medicine_batches b "
                    + "JOIN medicines m ON b.medicine_id = m.medicine_id "
                    + "WHERE b.medicine_id = ? "
                    + "ORDER BY b.expiry_date ASC, b.batch_id ASC";
            stmt = conn.prepareStatement(sql);
            stmt.setInt(1, medicineId);
            rs = stmt.executeQuery();
            while (rs.next()) {
                list.add(readBatchRow(rs));
            }
        } finally {
            Database.close(null, stmt, rs);
        }
        return list;
    }

    private boolean isMedicineCodeTaken(Connection conn, String code, int ignoreMedicineId) throws SQLException {
        PreparedStatement stmt = null;
        ResultSet rs = null;
        try {
            String sql = "SELECT COUNT(*) FROM medicines WHERE medicine_code = ? AND medicine_id <> ?";
            stmt = conn.prepareStatement(sql);
            stmt.setString(1, code);
            stmt.setInt(2, ignoreMedicineId);
            rs = stmt.executeQuery();
            return rs.next() && rs.getInt(1) > 0;
        } finally {
            Database.close(null, stmt, rs);
        }
    }

    private boolean isBatchNoTaken(Connection conn, int medicineId, String batchNo, int ignoreBatchId)
            throws SQLException {
        PreparedStatement stmt = null;
        ResultSet rs = null;
        try {
            String sql = "SELECT COUNT(*) FROM medicine_batches "
                    + "WHERE medicine_id = ? AND batch_no = ? AND batch_id <> ?";
            stmt = conn.prepareStatement(sql);
            stmt.setInt(1, medicineId);
            stmt.setString(2, batchNo);
            stmt.setInt(3, ignoreBatchId);
            rs = stmt.executeQuery();
            return rs.next() && rs.getInt(1) > 0;
        } finally {
            Database.close(null, stmt, rs);
        }
    }

    private int countBatchesForMedicine(Connection conn, int medicineId) throws SQLException {
        PreparedStatement stmt = null;
        ResultSet rs = null;
        try {
            stmt = conn.prepareStatement("SELECT COUNT(*) FROM medicine_batches WHERE medicine_id = ?");
            stmt.setInt(1, medicineId);
            rs = stmt.executeQuery();
            return rs.next() ? rs.getInt(1) : 0;
        } finally {
            Database.close(null, stmt, rs);
        }
    }

    private void rollbackQuietly(Connection conn) {
        if (conn != null) {
            try {
                conn.rollback();
            } catch (SQLException ignored) {
            }
        }
    }

    private void restoreAutoCommitQuietly(Connection conn) {
        if (conn != null) {
            try {
                conn.setAutoCommit(true);
            } catch (SQLException ignored) {
            }
        }
    }
}
