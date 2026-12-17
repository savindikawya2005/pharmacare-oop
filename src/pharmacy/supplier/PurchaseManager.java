package pharmacy.supplier;

import pharmacy.auth.ActivityLog;
import pharmacy.auth.RoleAccess;
import pharmacy.auth.Session;
import pharmacy.db.Database;
import pharmacy.error.AccessDeniedException;
import pharmacy.error.DuplicatePurchaseOrderException;
import pharmacy.error.InvalidInputException;
import pharmacy.error.InvalidPurchaseStateException;
import pharmacy.inventory.InventoryManager;
import pharmacy.model.PurchaseOrder;
import pharmacy.model.PurchaseOrderItem;
import pharmacy.model.StockReceipt;
import pharmacy.model.StockReceiptItem;
import pharmacy.model.Supplier;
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

// Manages purchase orders, goods receipt transactions (via InventoryManager), and file exports.
public class PurchaseManager implements PurchaseOperations {

    private static final String EXPORT_FOLDER = "exports";
    private static final DateTimeFormatter FILE_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
    private static final DateTimeFormatter DISPLAY_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final InventoryManager inventoryManager;
    private final SupplierManager supplierManager;

    public PurchaseManager() {
        this.inventoryManager = new InventoryManager();
        this.supplierManager = new SupplierManager();
    }

    public PurchaseManager(InventoryManager inventoryManager, SupplierManager supplierManager) {
        this.inventoryManager = inventoryManager != null ? inventoryManager : new InventoryManager();
        this.supplierManager = supplierManager != null ? supplierManager : new SupplierManager();
    }

    @Override
    public PurchaseOrder createPurchaseOrder(String poNumber, int supplierId, String rawOrderDate,
                                             String rawExpectedDate, String notes,
                                             ArrayList<PurchaseOrderItem> items)
            throws AccessDeniedException, InvalidInputException, DuplicatePurchaseOrderException, SQLException {

        Session.requireAccess(RoleAccess.SUPPLIERS);

        if (supplierId <= 0) {
            throw new InvalidInputException("Please select an active supplier.");
        }
        String cleanPoNo = PurchaseCheck.checkPoNumber(poNumber);
        LocalDate orderDate = PurchaseCheck.checkRequiredDate(rawOrderDate, "Order date");
        LocalDate expectedDate = PurchaseCheck.checkOptionalDate(rawExpectedDate, "Expected delivery date");
        PurchaseCheck.checkOrderDates(orderDate, expectedDate);
        String cleanNotes = PurchaseCheck.checkOptionalText(notes, "Notes", 255);

        if (items == null || items.isEmpty()) {
            throw new InvalidInputException("Add at least one medicine item to the purchase order.");
        }

        Supplier supplier = supplierManager.getSupplierById(supplierId);
        if (supplier == null) {
            throw new InvalidInputException("Selected supplier was not found.");
        }
        if (!supplier.isActive()) {
            throw new InvalidInputException("Cannot create a purchase order for an inactive supplier.");
        }

        double totalAmount = 0.0;
        for (PurchaseOrderItem item : items) {
            if (item.getMedicineId() <= 0 || item.getOrderedQty() <= 0 || item.getUnitCost() <= 0) {
                throw new InvalidInputException(
                        "Invalid quantity or unit cost for " + item.getMedicineName() + ".");
            }
            double lineTotal = roundMoney(item.getOrderedQty() * item.getUnitCost());
            item.setLineTotal(lineTotal);
            totalAmount = roundMoney(totalAmount + lineTotal);
        }

        String username = currentUsername();
        Connection conn = null;
        PreparedStatement poStmt = null;
        PreparedStatement itemStmt = null;
        ResultSet rs = null;

        try {
            conn = Database.getConnection();
            if (poNumberExists(conn, cleanPoNo)) {
                throw new DuplicatePurchaseOrderException("Purchase order '" + cleanPoNo + "' already exists.");
            }

            conn.setAutoCommit(false);

            String insertPo = "INSERT INTO purchase_orders "
                    + "(po_number, supplier_id, order_date, expected_date, status, total_amount, "
                    + "notes, created_by, created_at) "
                    + "VALUES (?, ?, ?, ?, 'PENDING', ?, ?, ?, ?)";
            poStmt = conn.prepareStatement(insertPo, Statement.RETURN_GENERATED_KEYS);
            poStmt.setString(1, cleanPoNo);
            poStmt.setInt(2, supplierId);
            poStmt.setDate(3, Date.valueOf(orderDate));
            if (expectedDate != null) {
                poStmt.setDate(4, Date.valueOf(expectedDate));
            } else {
                poStmt.setDate(4, null);
            }
            poStmt.setDouble(5, totalAmount);
            poStmt.setString(6, cleanNotes.isEmpty() ? null : cleanNotes);
            poStmt.setString(7, username);
            poStmt.setTimestamp(8, Timestamp.valueOf(LocalDateTime.now()));
            poStmt.executeUpdate();

            int newPoId = 0;
            rs = poStmt.getGeneratedKeys();
            if (rs.next()) {
                newPoId = rs.getInt(1);
            }

            String insertItem = "INSERT INTO purchase_order_items "
                    + "(po_id, medicine_id, medicine_code, medicine_name, ordered_qty, received_qty, unit_cost, line_total) "
                    + "VALUES (?, ?, ?, ?, ?, 0, ?, ?)";
            itemStmt = conn.prepareStatement(insertItem);

            for (PurchaseOrderItem item : items) {
                itemStmt.setInt(1, newPoId);
                itemStmt.setInt(2, item.getMedicineId());
                itemStmt.setString(3, item.getMedicineCode());
                itemStmt.setString(4, item.getMedicineName());
                itemStmt.setInt(5, item.getOrderedQty());
                itemStmt.setDouble(6, item.getUnitCost());
                itemStmt.setDouble(7, item.getLineTotal());
                itemStmt.executeUpdate();
            }

            conn.commit();

            ActivityLog.record(username,
                    "Created purchase order " + cleanPoNo + " for " + supplier.getCompanyName()
                            + String.format(" (LKR %.2f)", totalAmount));

            return getPurchaseOrderById(newPoId);
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw e;
        } finally {
            restoreAutoCommitQuietly(conn);
            Database.close(null, itemStmt, null);
            Database.close(conn, poStmt, rs);
        }
    }

    @Override
    public ArrayList<PurchaseOrder> getAllPurchaseOrders() throws AccessDeniedException, SQLException {
        return findPurchaseOrders("", "ALL", 0);
    }

    // Method Overloading 1: search purchase orders by keyword only
    @Override
    public ArrayList<PurchaseOrder> findPurchaseOrders(String keyword) throws AccessDeniedException, SQLException {
        return findPurchaseOrders(keyword, "ALL", 0);
    }

    // Method Overloading 2: search purchase orders by keyword, status, and supplier
    @Override
    public ArrayList<PurchaseOrder> findPurchaseOrders(String keyword, String statusFilter, int supplierId)
            throws AccessDeniedException, SQLException {

        Session.requireAccess(RoleAccess.SUPPLIERS);

        String query = PurchaseCheck.cleanText(keyword).toLowerCase();
        ArrayList<PurchaseOrder> list = new ArrayList<>();
        HashMap<Integer, ArrayList<PurchaseOrderItem>> itemsByPo = new HashMap<>();

        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;

        try {
            conn = Database.getConnection();

            for (PurchaseOrderItem item : loadAllPoItems(conn)) {
                itemsByPo.computeIfAbsent(item.getPoId(), k -> new ArrayList<>()).add(item);
            }

            String sql = "SELECT po.*, s.supplier_code, s.company_name "
                    + "FROM purchase_orders po "
                    + "JOIN suppliers s ON po.supplier_id = s.supplier_id "
                    + "ORDER BY po.order_date DESC, po.po_id DESC";
            ps = conn.prepareStatement(sql);
            rs = ps.executeQuery();

            while (rs.next()) {
                PurchaseOrder po = readPurchaseOrderRow(rs);
                po.setItems(itemsByPo.get(po.getDocumentId()));

                boolean textOk = query.isEmpty() || matchesPoKeyword(po, query);
                boolean statusOk = matchesPoStatusFilter(po, statusFilter);
                boolean supplierOk = supplierId <= 0 || po.getSupplierId() == supplierId;

                if (textOk && statusOk && supplierOk) {
                    list.add(po);
                }
            }
        } finally {
            Database.close(conn, ps, rs);
        }
        return list;
    }

    @Override
    public PurchaseOrder getPurchaseOrderById(int poId) throws AccessDeniedException, SQLException {
        Session.requireAccess(RoleAccess.SUPPLIERS);

        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;

        try {
            conn = Database.getConnection();
            String sql = "SELECT po.*, s.supplier_code, s.company_name "
                    + "FROM purchase_orders po "
                    + "JOIN suppliers s ON po.supplier_id = s.supplier_id "
                    + "WHERE po.po_id = ?";
            ps = conn.prepareStatement(sql);
            ps.setInt(1, poId);
            rs = ps.executeQuery();
            if (rs.next()) {
                PurchaseOrder po = readPurchaseOrderRow(rs);
                po.setItems(loadItemsForPo(conn, poId));
                return po;
            }
            return null;
        } finally {
            Database.close(conn, ps, rs);
        }
    }

    @Override
    public void approvePurchaseOrder(int poId)
            throws AccessDeniedException, InvalidPurchaseStateException, SQLException {

        Session.requireAccess(RoleAccess.SUPPLIERS);

        PurchaseOrder po = getPurchaseOrderById(poId);
        if (po == null) {
            throw new InvalidPurchaseStateException("Selected purchase order was not found.");
        }
        if (!po.canApprove()) {
            throw new InvalidPurchaseStateException(
                    "Only PENDING purchase orders can be approved/ordered (current: " + po.getStatus() + ").");
        }

        String username = currentUsername();
        Connection conn = null;
        PreparedStatement ps = null;

        try {
            conn = Database.getConnection();
            String sql = "UPDATE purchase_orders SET status = 'ORDERED', approved_by = ?, approved_at = ? "
                    + "WHERE po_id = ?";
            ps = conn.prepareStatement(sql);
            ps.setString(1, username);
            ps.setTimestamp(2, Timestamp.valueOf(LocalDateTime.now()));
            ps.setInt(3, poId);
            ps.executeUpdate();

            ActivityLog.record(username, "Approved/ordered purchase order " + po.getDocumentNo());
        } finally {
            Database.close(conn, ps, null);
        }
    }

    @Override
    public void cancelPurchaseOrder(int poId, String reason)
            throws AccessDeniedException, InvalidInputException, InvalidPurchaseStateException, SQLException {

        Session.requireAccess(RoleAccess.SUPPLIERS);

        String cleanReason = PurchaseCheck.checkCancelReason(reason);
        PurchaseOrder po = getPurchaseOrderById(poId);
        if (po == null) {
            throw new InvalidPurchaseStateException("Selected purchase order was not found.");
        }
        if (!po.canCancel()) {
            throw new InvalidPurchaseStateException(
                    "Only PENDING or ORDERED purchase orders with no deliveries can be cancelled (current: "
                            + po.getStatus() + ").");
        }

        String updatedNotes = po.getNotes().isEmpty()
                ? "Cancelled: " + cleanReason
                : po.getNotes() + " | Cancelled: " + cleanReason;
        if (updatedNotes.length() > 255) {
            updatedNotes = updatedNotes.substring(0, 255);
        }

        Connection conn = null;
        PreparedStatement ps = null;

        try {
            conn = Database.getConnection();
            ps = conn.prepareStatement("UPDATE purchase_orders SET status = 'CANCELLED', notes = ? WHERE po_id = ?");
            ps.setString(1, updatedNotes);
            ps.setInt(2, poId);
            ps.executeUpdate();

            ActivityLog.record(currentUsername(),
                    "Cancelled purchase order " + po.getDocumentNo() + " (" + cleanReason + ")");
        } finally {
            Database.close(conn, ps, null);
        }
    }

    @Override
    public void deletePurchaseOrder(int poId)
            throws AccessDeniedException, InvalidPurchaseStateException, SQLException {

        Session.requireAccess(RoleAccess.SUPPLIERS);

        PurchaseOrder po = getPurchaseOrderById(poId);
        if (po == null) {
            throw new InvalidPurchaseStateException("Selected purchase order was not found.");
        }
        if (!po.canDelete()) {
            throw new InvalidPurchaseStateException(
                    "Only PENDING or CANCELLED purchase orders with no stock receipts can be deleted.");
        }

        Connection conn = null;
        PreparedStatement ps = null;

        try {
            conn = Database.getConnection();
            if (countReceiptsForPo(conn, poId) > 0) {
                throw new InvalidPurchaseStateException(
                        "Cannot delete a purchase order that already has stock receipts.");
            }
            ps = conn.prepareStatement("DELETE FROM purchase_orders WHERE po_id = ?");
            ps.setInt(1, poId);
            ps.executeUpdate();

            ActivityLog.record(currentUsername(), "Deleted purchase order " + po.getDocumentNo());
        } finally {
            Database.close(conn, ps, null);
        }
    }

    // Confirms goods delivery in a single JDBC transaction and updates medicine_batches via InventoryManager
    @Override
    public StockReceipt receiveStock(String receiptNo, int poId, String rawReceivedDate,
                                     String supplierInvoiceNo, String notes,
                                     ArrayList<StockReceiptItem> receivedItems)
            throws AccessDeniedException, InvalidInputException, DuplicatePurchaseOrderException,
            InvalidPurchaseStateException, SQLException {

        Session.requireAccess(RoleAccess.SUPPLIERS);

        String cleanReceiptNo = PurchaseCheck.checkReceiptNumber(receiptNo);
        LocalDate receivedDate = PurchaseCheck.checkRequiredDate(rawReceivedDate, "Received date");
        String cleanInvoiceNo = PurchaseCheck.checkOptionalText(supplierInvoiceNo, "Supplier invoice number", 60);
        String cleanNotes = PurchaseCheck.checkOptionalText(notes, "Receipt notes", 255);

        if (poId <= 0) {
            throw new InvalidInputException("Please select an open purchase order.");
        }
        if (receivedItems == null || receivedItems.isEmpty()) {
            throw new InvalidInputException("Enter at least one item quantity (> 0) to receive.");
        }

        String username = currentUsername();
        Connection conn = null;
        PreparedStatement grnStmt = null;
        PreparedStatement grnItemStmt = null;
        PreparedStatement updateItemStmt = null;
        PreparedStatement updatePoStmt = null;
        ResultSet rs = null;

        try {
            conn = Database.getConnection();
            if (receiptNoExists(conn, cleanReceiptNo)) {
                throw new DuplicatePurchaseOrderException("Receipt number '" + cleanReceiptNo + "' already exists.");
            }

            conn.setAutoCommit(false);

            PurchaseOrder po = loadPoWithItemsForUpdate(conn, poId);
            if (po == null) {
                throw new InvalidPurchaseStateException("Selected purchase order was not found.");
            }
            if (!po.canReceiveStock()) {
                throw new InvalidPurchaseStateException(
                        "Purchase order " + po.getDocumentNo() + " cannot receive stock (status: "
                                + po.getStatus() + "). Approve PENDING orders first.");
            }

            HashMap<Integer, PurchaseOrderItem> poItemMap = new HashMap<>();
            for (PurchaseOrderItem poItem : po.getItems()) {
                poItemMap.put(poItem.getPoItemId(), poItem);
            }

            double totalValue = 0.0;
            for (StockReceiptItem item : receivedItems) {
                PurchaseOrderItem poItem = poItemMap.get(item.getPoItemId());
                if (poItem == null) {
                    throw new InvalidInputException("Invalid purchase order line item selected.");
                }
                if (item.getReceivedQty() <= 0) {
                    throw new InvalidInputException(
                            "Received quantity must be greater than 0 for " + poItem.getMedicineName() + ".");
                }
                if (item.getReceivedQty() > poItem.getRemainingQty()) {
                    throw new InvalidPurchaseStateException(
                            "Cannot receive " + item.getReceivedQty() + " units of " + poItem.getMedicineName()
                                    + "; only " + poItem.getRemainingQty() + " unit(s) remain on this order.");
                }
                String cleanBatch = PurchaseCheck.checkBatchNo(item.getBatchNo());
                item.setBatchNo(cleanBatch);

                if (item.getExpiryDate() == null || item.getExpiryDate().isBefore(LocalDate.now())) {
                    throw new InvalidInputException(
                            "Expiry date for " + poItem.getMedicineName()
                                    + " must be today or in the future.");
                }

                item.setMedicineId(poItem.getMedicineId());
                item.setMedicineName(poItem.getMedicineName());
                item.setUnitCost(poItem.getUnitCost());
                double lineTotal = roundMoney(item.getReceivedQty() * poItem.getUnitCost());
                item.setLineTotal(lineTotal);
                totalValue = roundMoney(totalValue + lineTotal);
            }

            String insertGrn = "INSERT INTO stock_receipts "
                    + "(receipt_no, po_id, supplier_id, received_date, supplier_invoice_no, "
                    + "total_value, notes, received_by, created_at) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
            grnStmt = conn.prepareStatement(insertGrn, Statement.RETURN_GENERATED_KEYS);
            grnStmt.setString(1, cleanReceiptNo);
            grnStmt.setInt(2, poId);
            grnStmt.setInt(3, po.getSupplierId());
            grnStmt.setDate(4, Date.valueOf(receivedDate));
            grnStmt.setString(5, cleanInvoiceNo.isEmpty() ? null : cleanInvoiceNo);
            grnStmt.setDouble(6, totalValue);
            grnStmt.setString(7, cleanNotes.isEmpty() ? null : cleanNotes);
            grnStmt.setString(8, username);
            grnStmt.setTimestamp(9, Timestamp.valueOf(LocalDateTime.now()));
            grnStmt.executeUpdate();

            int newReceiptId = 0;
            rs = grnStmt.getGeneratedKeys();
            if (rs.next()) {
                newReceiptId = rs.getInt(1);
            }

            String insertGrnItem = "INSERT INTO stock_receipt_items "
                    + "(receipt_id, po_item_id, medicine_id, medicine_name, batch_id, batch_no, "
                    + "expiry_date, received_qty, unit_cost, line_total) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
            grnItemStmt = conn.prepareStatement(insertGrnItem);

            updateItemStmt = conn.prepareStatement(
                    "UPDATE purchase_order_items SET received_qty = received_qty + ? WHERE po_item_id = ?");

            for (StockReceiptItem item : receivedItems) {
                // Delegate batch creation/increment to Member 2's InventoryManager inside the same transaction
                int batchId = inventoryManager.receiveBatchStock(
                        conn,
                        item.getMedicineId(),
                        item.getBatchNo(),
                        item.getExpiryDate(),
                        item.getReceivedQty()
                );
                item.setBatchId(batchId);

                grnItemStmt.setInt(1, newReceiptId);
                grnItemStmt.setInt(2, item.getPoItemId());
                grnItemStmt.setInt(3, item.getMedicineId());
                grnItemStmt.setString(4, item.getMedicineName());
                if (batchId > 0) {
                    grnItemStmt.setInt(5, batchId);
                } else {
                    grnItemStmt.setNull(5, java.sql.Types.INTEGER);
                }
                grnItemStmt.setString(6, item.getBatchNo());
                grnItemStmt.setDate(7, Date.valueOf(item.getExpiryDate()));
                grnItemStmt.setInt(8, item.getReceivedQty());
                grnItemStmt.setDouble(9, item.getUnitCost());
                grnItemStmt.setDouble(10, item.getLineTotal());
                grnItemStmt.executeUpdate();

                updateItemStmt.setInt(1, item.getReceivedQty());
                updateItemStmt.setInt(2, item.getPoItemId());
                updateItemStmt.executeUpdate();

                // Update in-memory received qty to determine new PO status accurately
                PurchaseOrderItem tracked = poItemMap.get(item.getPoItemId());
                tracked.setReceivedQty(tracked.getReceivedQty() + item.getReceivedQty());
            }

            boolean allReceived = true;
            for (PurchaseOrderItem poItem : po.getItems()) {
                if (!poItem.isFullyReceived()) {
                    allReceived = false;
                    break;
                }
            }
            String nextPoStatus = allReceived ? "RECEIVED" : "PARTIAL";

            updatePoStmt = conn.prepareStatement("UPDATE purchase_orders SET status = ? WHERE po_id = ?");
            updatePoStmt.setString(1, nextPoStatus);
            updatePoStmt.setInt(2, poId);
            updatePoStmt.executeUpdate();

            conn.commit();

            ActivityLog.record(username,
                    "Received stock " + cleanReceiptNo + " against " + po.getDocumentNo()
                            + " -> PO status: " + nextPoStatus + String.format(" (LKR %.2f)", totalValue));

            return getStockReceiptById(newReceiptId);
        } catch (SQLException | InvalidInputException | DuplicatePurchaseOrderException
                 | InvalidPurchaseStateException ex) {
            rollbackQuietly(conn);
            throw ex;
        } finally {
            restoreAutoCommitQuietly(conn);
            Database.close(null, updatePoStmt, null);
            Database.close(null, updateItemStmt, null);
            Database.close(null, grnItemStmt, null);
            Database.close(conn, grnStmt, rs);
        }
    }

    @Override
    public ArrayList<StockReceipt> getAllStockReceipts() throws AccessDeniedException, SQLException {
        return loadStockReceipts(0);
    }

    @Override
    public ArrayList<StockReceipt> getStockReceiptsForOrder(int poId) throws AccessDeniedException, SQLException {
        return loadStockReceipts(poId);
    }

    public StockReceipt getStockReceiptById(int receiptId) throws AccessDeniedException, SQLException {
        Session.requireAccess(RoleAccess.SUPPLIERS);

        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;

        try {
            conn = Database.getConnection();
            String sql = "SELECT sr.*, po.po_number, s.company_name "
                    + "FROM stock_receipts sr "
                    + "JOIN purchase_orders po ON sr.po_id = po.po_id "
                    + "JOIN suppliers s ON sr.supplier_id = s.supplier_id "
                    + "WHERE sr.receipt_id = ?";
            ps = conn.prepareStatement(sql);
            ps.setInt(1, receiptId);
            rs = ps.executeQuery();
            if (rs.next()) {
                StockReceipt sr = readStockReceiptRow(rs);
                sr.setItems(loadItemsForReceipt(conn, receiptId));
                return sr;
            }
            return null;
        } finally {
            Database.close(conn, ps, rs);
        }
    }

    @Override
    public HashMap<String, Integer> countOrdersByStatus() throws AccessDeniedException, SQLException {
        HashMap<String, Integer> counts = new HashMap<>();
        counts.put("PENDING", 0);
        counts.put("ORDERED", 0);
        counts.put("PARTIAL", 0);
        counts.put("RECEIVED", 0);
        counts.put("CANCELLED", 0);

        for (PurchaseOrder po : getAllPurchaseOrders()) {
            String key = po.getStatus();
            counts.put(key, counts.getOrDefault(key, 0) + 1);
        }
        return counts;
    }

    public String generateNextPoNumber() throws AccessDeniedException, SQLException {
        Session.requireAccess(RoleAccess.SUPPLIERS);
        return generateNextCode("purchase_orders", "po_id", "PO-" + LocalDate.now().getYear() + "-");
    }

    public String generateNextReceiptNumber() throws AccessDeniedException, SQLException {
        Session.requireAccess(RoleAccess.SUPPLIERS);
        return generateNextCode("stock_receipts", "receipt_id", "GRN-" + LocalDate.now().getYear() + "-");
    }

    @Override
    public String exportPurchaseOrderSlip(int poId)
            throws AccessDeniedException, InvalidInputException, SQLException, IOException {

        Session.requireAccess(RoleAccess.SUPPLIERS);
        PurchaseOrder po = getPurchaseOrderById(poId);
        if (po == null) {
            throw new InvalidInputException("Selected purchase order was not found.");
        }

        File folder = new File(EXPORT_FOLDER);
        if (!folder.exists()) {
            folder.mkdirs();
        }

        String stamp = LocalDateTime.now().format(FILE_TIME_FORMAT);
        File file = new File(folder, "purchase_order_" + po.getDocumentNo() + "_" + stamp + ".txt");

        BufferedWriter writer = null;
        try {
            writer = new BufferedWriter(new FileWriter(file));
            writer.write("PHARMACY MANAGEMENT SYSTEM - PURCHASE ORDER");
            writer.newLine();
            writer.write("==================================================================");
            writer.newLine();
            writer.write("PO Number     : " + po.getDocumentNo());
            writer.newLine();
            writer.write("Supplier      : " + po.getSupplierName());
            writer.newLine();
            writer.write("Order Date    : " + po.getDocumentDate());
            writer.newLine();
            writer.write("Expected Date : " + (po.getExpectedDate() != null ? po.getExpectedDate() : "Not set"));
            writer.newLine();
            writer.write("Status        : " + po.getStatus());
            writer.newLine();
            writer.write("Created By    : " + po.getCreatedBy());
            writer.newLine();
            if (po.getApprovedBy() != null && !po.getApprovedBy().isEmpty()) {
                writer.write("Approved By   : " + po.getApprovedBy());
                writer.newLine();
            }
            if (!po.getNotes().isEmpty()) {
                writer.write("Notes         : " + po.getNotes());
                writer.newLine();
            }
            writer.write("------------------------------------------------------------------");
            writer.newLine();
            writer.write(String.format("%-10s %-26s %7s %7s %10s",
                    "Code", "Medicine", "Ord", "Recv", "Total(LKR)"));
            writer.newLine();
            writer.write("------------------------------------------------------------------");
            writer.newLine();

            for (PurchaseOrderItem item : po.getItems()) {
                writer.write(String.format("%-10s %-26s %7d %7d %10.2f",
                        item.getMedicineCode(),
                        truncate(item.getMedicineName(), 26),
                        item.getOrderedQty(),
                        item.getReceivedQty(),
                        item.getLineTotal()));
                writer.newLine();
            }

            writer.write("------------------------------------------------------------------");
            writer.newLine();
            writer.write(String.format("TOTAL ORDER AMOUNT: LKR %.2f", po.getTotalAmount()));
            writer.newLine();
            writer.write("Generated: " + LocalDateTime.now().format(DISPLAY_TIME_FORMAT));
            writer.newLine();

            ActivityLog.record(currentUsername(), "Exported PO slip " + po.getDocumentNo() + " to " + file.getPath());
            return file.getPath();
        } finally {
            closeWriterQuietly(writer);
        }
    }

    @Override
    public String exportStockReceiptNote(int receiptId)
            throws AccessDeniedException, InvalidInputException, SQLException, IOException {

        Session.requireAccess(RoleAccess.SUPPLIERS);
        StockReceipt sr = getStockReceiptById(receiptId);
        if (sr == null) {
            throw new InvalidInputException("Selected stock receipt was not found.");
        }

        File folder = new File(EXPORT_FOLDER);
        if (!folder.exists()) {
            folder.mkdirs();
        }

        String stamp = LocalDateTime.now().format(FILE_TIME_FORMAT);
        File file = new File(folder, "stock_receipt_" + sr.getDocumentNo() + "_" + stamp + ".txt");

        BufferedWriter writer = null;
        try {
            writer = new BufferedWriter(new FileWriter(file));
            writer.write("PHARMACY MANAGEMENT SYSTEM - GOODS RECEIVED NOTE (GRN)");
            writer.newLine();
            writer.write("==================================================================");
            writer.newLine();
            writer.write("Receipt No    : " + sr.getDocumentNo());
            writer.newLine();
            writer.write("Purchase Order: " + sr.getPoNumber());
            writer.newLine();
            writer.write("Supplier      : " + sr.getSupplierName());
            writer.newLine();
            writer.write("Received Date : " + sr.getDocumentDate());
            writer.newLine();
            writer.write("Supplier Inv  : "
                    + (sr.getSupplierInvoiceNo().isEmpty() ? "N/A" : sr.getSupplierInvoiceNo()));
            writer.newLine();
            writer.write("Received By   : " + sr.getCreatedBy());
            writer.newLine();
            if (!sr.getNotes().isEmpty()) {
                writer.write("Notes         : " + sr.getNotes());
                writer.newLine();
            }
            writer.write("------------------------------------------------------------------");
            writer.newLine();
            writer.write(String.format("%-24s %-14s %-12s %5s %10s",
                    "Medicine", "Batch No", "Expiry", "Qty", "Value"));
            writer.newLine();
            writer.write("------------------------------------------------------------------");
            writer.newLine();

            for (StockReceiptItem item : sr.getItems()) {
                writer.write(String.format("%-24s %-14s %-12s %5d %10.2f",
                        truncate(item.getMedicineName(), 24),
                        truncate(item.getBatchNo(), 14),
                        item.getExpiryDate(),
                        item.getReceivedQty(),
                        item.getLineTotal()));
                writer.newLine();
            }

            writer.write("------------------------------------------------------------------");
            writer.newLine();
            writer.write(String.format("TOTAL RECEIVED VALUE: LKR %.2f", sr.getTotalValue()));
            writer.newLine();
            writer.write("Generated: " + LocalDateTime.now().format(DISPLAY_TIME_FORMAT));
            writer.newLine();

            ActivityLog.record(currentUsername(), "Exported GRN " + sr.getDocumentNo() + " to " + file.getPath());
            return file.getPath();
        } finally {
            closeWriterQuietly(writer);
        }
    }

    // --- Private helper methods ---

    private ArrayList<StockReceipt> loadStockReceipts(int poIdFilter)
            throws AccessDeniedException, SQLException {

        Session.requireAccess(RoleAccess.SUPPLIERS);

        ArrayList<StockReceipt> list = new ArrayList<>();
        HashMap<Integer, ArrayList<StockReceiptItem>> itemsByReceipt = new HashMap<>();

        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;

        try {
            conn = Database.getConnection();
            for (StockReceiptItem item : loadAllReceiptItems(conn)) {
                itemsByReceipt.computeIfAbsent(item.getReceiptId(), k -> new ArrayList<>()).add(item);
            }

            String sql = "SELECT sr.*, po.po_number, s.company_name "
                    + "FROM stock_receipts sr "
                    + "JOIN purchase_orders po ON sr.po_id = po.po_id "
                    + "JOIN suppliers s ON sr.supplier_id = s.supplier_id ";
            if (poIdFilter > 0) {
                sql += "WHERE sr.po_id = ? ";
            }
            sql += "ORDER BY sr.received_date DESC, sr.receipt_id DESC";

            ps = conn.prepareStatement(sql);
            if (poIdFilter > 0) {
                ps.setInt(1, poIdFilter);
            }
            rs = ps.executeQuery();

            while (rs.next()) {
                StockReceipt sr = readStockReceiptRow(rs);
                sr.setItems(itemsByReceipt.get(sr.getDocumentId()));
                list.add(sr);
            }
        } finally {
            Database.close(conn, ps, rs);
        }
        return list;
    }

    private PurchaseOrder loadPoWithItemsForUpdate(Connection conn, int poId) throws SQLException {
        PreparedStatement ps = null;
        ResultSet rs = null;
        try {
            String sql = "SELECT po.*, s.supplier_code, s.company_name "
                    + "FROM purchase_orders po "
                    + "JOIN suppliers s ON po.supplier_id = s.supplier_id "
                    + "WHERE po.po_id = ?";
            ps = conn.prepareStatement(sql);
            ps.setInt(1, poId);
            rs = ps.executeQuery();
            if (!rs.next()) {
                return null;
            }
            PurchaseOrder po = readPurchaseOrderRow(rs);
            po.setItems(loadItemsForPo(conn, poId));
            return po;
        } finally {
            Database.close(null, ps, rs);
        }
    }

    private ArrayList<PurchaseOrderItem> loadAllPoItems(Connection conn) throws SQLException {
        ArrayList<PurchaseOrderItem> items = new ArrayList<>();
        PreparedStatement ps = null;
        ResultSet rs = null;
        try {
            ps = conn.prepareStatement("SELECT * FROM purchase_order_items ORDER BY po_item_id ASC");
            rs = ps.executeQuery();
            while (rs.next()) {
                items.add(readPoItemRow(rs));
            }
        } finally {
            Database.close(null, ps, rs);
        }
        return items;
    }

    private ArrayList<PurchaseOrderItem> loadItemsForPo(Connection conn, int poId) throws SQLException {
        ArrayList<PurchaseOrderItem> items = new ArrayList<>();
        PreparedStatement ps = null;
        ResultSet rs = null;
        try {
            ps = conn.prepareStatement("SELECT * FROM purchase_order_items WHERE po_id = ? ORDER BY po_item_id ASC");
            ps.setInt(1, poId);
            rs = ps.executeQuery();
            while (rs.next()) {
                items.add(readPoItemRow(rs));
            }
        } finally {
            Database.close(null, ps, rs);
        }
        return items;
    }

    private ArrayList<StockReceiptItem> loadAllReceiptItems(Connection conn) throws SQLException {
        ArrayList<StockReceiptItem> items = new ArrayList<>();
        PreparedStatement ps = null;
        ResultSet rs = null;
        try {
            ps = conn.prepareStatement("SELECT * FROM stock_receipt_items ORDER BY receipt_item_id ASC");
            rs = ps.executeQuery();
            while (rs.next()) {
                items.add(readReceiptItemRow(rs));
            }
        } finally {
            Database.close(null, ps, rs);
        }
        return items;
    }

    private ArrayList<StockReceiptItem> loadItemsForReceipt(Connection conn, int receiptId) throws SQLException {
        ArrayList<StockReceiptItem> items = new ArrayList<>();
        PreparedStatement ps = null;
        ResultSet rs = null;
        try {
            ps = conn.prepareStatement(
                    "SELECT * FROM stock_receipt_items WHERE receipt_id = ? ORDER BY receipt_item_id ASC");
            ps.setInt(1, receiptId);
            rs = ps.executeQuery();
            while (rs.next()) {
                items.add(readReceiptItemRow(rs));
            }
        } finally {
            Database.close(null, ps, rs);
        }
        return items;
    }

    private PurchaseOrder readPurchaseOrderRow(ResultSet rs) throws SQLException {
        Date orderDate = rs.getDate("order_date");
        Date expectedDate = rs.getDate("expected_date");
        Timestamp approvedTs = rs.getTimestamp("approved_at");
        Timestamp createdTs = rs.getTimestamp("created_at");
        String notes = rs.getString("notes");

        return new PurchaseOrder(
                rs.getInt("po_id"),
                rs.getString("po_number"),
                rs.getInt("supplier_id"),
                rs.getString("company_name"),
                orderDate != null ? orderDate.toLocalDate() : LocalDate.now(),
                expectedDate != null ? expectedDate.toLocalDate() : null,
                rs.getString("status"),
                rs.getDouble("total_amount"),
                notes != null ? notes : "",
                rs.getString("approved_by"),
                approvedTs != null ? approvedTs.toLocalDateTime() : null,
                rs.getString("created_by"),
                createdTs != null ? createdTs.toLocalDateTime() : LocalDateTime.now()
        );
    }

    private PurchaseOrderItem readPoItemRow(ResultSet rs) throws SQLException {
        return new PurchaseOrderItem(
                rs.getInt("po_item_id"),
                rs.getInt("po_id"),
                rs.getInt("medicine_id"),
                rs.getString("medicine_code"),
                rs.getString("medicine_name"),
                rs.getInt("ordered_qty"),
                rs.getInt("received_qty"),
                rs.getDouble("unit_cost"),
                rs.getDouble("line_total")
        );
    }

    private StockReceipt readStockReceiptRow(ResultSet rs) throws SQLException {
        Date recvDate = rs.getDate("received_date");
        Timestamp createdTs = rs.getTimestamp("created_at");
        String invNo = rs.getString("supplier_invoice_no");
        String notes = rs.getString("notes");

        return new StockReceipt(
                rs.getInt("receipt_id"),
                rs.getString("receipt_no"),
                rs.getInt("po_id"),
                rs.getString("po_number"),
                rs.getInt("supplier_id"),
                rs.getString("company_name"),
                recvDate != null ? recvDate.toLocalDate() : LocalDate.now(),
                invNo != null ? invNo : "",
                rs.getDouble("total_value"),
                notes != null ? notes : "",
                rs.getString("received_by"),
                createdTs != null ? createdTs.toLocalDateTime() : LocalDateTime.now()
        );
    }

    private StockReceiptItem readReceiptItemRow(ResultSet rs) throws SQLException {
        Date expiryDate = rs.getDate("expiry_date");
        int batchId = rs.getInt("batch_id");
        if (rs.wasNull()) {
            batchId = 0;
        }
        return new StockReceiptItem(
                rs.getInt("receipt_item_id"),
                rs.getInt("receipt_id"),
                rs.getInt("po_item_id"),
                rs.getInt("medicine_id"),
                rs.getString("medicine_name"),
                batchId,
                rs.getString("batch_no"),
                expiryDate != null ? expiryDate.toLocalDate() : LocalDate.now(),
                rs.getInt("received_qty"),
                rs.getDouble("unit_cost"),
                rs.getDouble("line_total")
        );
    }

    private boolean matchesPoKeyword(PurchaseOrder po, String query) {
        if (po.getDocumentNo().toLowerCase().contains(query)
                || po.getSupplierName().toLowerCase().contains(query)
                || po.getNotes().toLowerCase().contains(query)) {
            return true;
        }
        for (PurchaseOrderItem item : po.getItems()) {
            if (item.getMedicineName().toLowerCase().contains(query)
                    || item.getMedicineCode().toLowerCase().contains(query)) {
                return true;
            }
        }
        return false;
    }

    private boolean matchesPoStatusFilter(PurchaseOrder po, String statusFilter) {
        if (statusFilter == null || "ALL".equalsIgnoreCase(statusFilter)) {
            return true;
        }
        if ("OVERDUE".equalsIgnoreCase(statusFilter)) {
            return po.isOverdue();
        }
        return po.getStatus().equalsIgnoreCase(statusFilter);
    }

    private boolean poNumberExists(Connection conn, String poNumber) throws SQLException {
        PreparedStatement ps = null;
        ResultSet rs = null;
        try {
            ps = conn.prepareStatement("SELECT COUNT(*) FROM purchase_orders WHERE UPPER(po_number) = ?");
            ps.setString(1, poNumber.toUpperCase());
            rs = ps.executeQuery();
            return rs.next() && rs.getInt(1) > 0;
        } finally {
            Database.close(null, ps, rs);
        }
    }

    private boolean receiptNoExists(Connection conn, String receiptNo) throws SQLException {
        PreparedStatement ps = null;
        ResultSet rs = null;
        try {
            ps = conn.prepareStatement("SELECT COUNT(*) FROM stock_receipts WHERE UPPER(receipt_no) = ?");
            ps.setString(1, receiptNo.toUpperCase());
            rs = ps.executeQuery();
            return rs.next() && rs.getInt(1) > 0;
        } finally {
            Database.close(null, ps, rs);
        }
    }

    private int countReceiptsForPo(Connection conn, int poId) throws SQLException {
        PreparedStatement ps = null;
        ResultSet rs = null;
        try {
            ps = conn.prepareStatement("SELECT COUNT(*) FROM stock_receipts WHERE po_id = ?");
            ps.setInt(1, poId);
            rs = ps.executeQuery();
            return rs.next() ? rs.getInt(1) : 0;
        } finally {
            Database.close(null, ps, rs);
        }
    }

    private String generateNextCode(String tableName, String idColumn, String prefix) throws SQLException {
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;
        try {
            conn = Database.getConnection();
            ps = conn.prepareStatement("SELECT COALESCE(MAX(" + idColumn + "), 0) FROM " + tableName);
            rs = ps.executeQuery();
            int nextSeq = (rs.next() ? rs.getInt(1) : 0) + 101;
            return prefix + String.format("%03d", nextSeq);
        } finally {
            Database.close(conn, ps, rs);
        }
    }

    private double roundMoney(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private String truncate(String value, int maxLen) {
        if (value == null) {
            return "";
        }
        return value.length() <= maxLen ? value : value.substring(0, maxLen - 2) + "..";
    }

    private String currentUsername() {
        User user = Session.getCurrentUser();
        return user != null ? user.getUsername() : "system";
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

    private void closeWriterQuietly(BufferedWriter writer) {
        if (writer != null) {
            try {
                writer.close();
            } catch (IOException ignored) {
            }
        }
    }
}
