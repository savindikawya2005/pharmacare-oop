package pharmacy.sales;

import pharmacy.auth.ActivityLog;
import pharmacy.auth.RoleAccess;
import pharmacy.auth.Session;
import pharmacy.db.Database;
import pharmacy.error.AccessDeniedException;
import pharmacy.error.DuplicateInvoiceException;
import pharmacy.error.ExpiredBatchException;
import pharmacy.error.InsufficientStockException;
import pharmacy.error.InvalidInputException;
import pharmacy.error.PaymentException;
import pharmacy.inventory.InventoryManager;
import pharmacy.model.Invoice;
import pharmacy.model.InvoiceStatus;
import pharmacy.model.Payment;
import pharmacy.model.PaymentMethod;
import pharmacy.model.SaleItem;
import pharmacy.model.SaleItemBatch;
import pharmacy.model.User;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.sql.Connection;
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
import java.util.Map;

// Manages sales checkout, batch stock deduction via InventoryManager, invoices, payments, voids, and receipts.
public class SalesManager implements SalesOperations {

    private static final String EXPORT_FOLDER = "exports";
    private static final DateTimeFormatter FILE_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
    private static final DateTimeFormatter DISPLAY_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final InventoryManager inventoryManager;

    public SalesManager() {
        this.inventoryManager = new InventoryManager();
    }

    public SalesManager(InventoryManager inventoryManager) {
        this.inventoryManager = inventoryManager != null ? inventoryManager : new InventoryManager();
    }

    @Override
    public Invoice createSale(String customerName, String customerPhone, String prescriptionRef,
                              String rawDiscountPercent, String notes, ArrayList<SaleItem> cartItems,
                              PaymentMethod paymentMethod, String rawAmountTendered,
                              String paymentReference, boolean allowPartial)
            throws AccessDeniedException, InvalidInputException, DuplicateInvoiceException,
            InsufficientStockException, ExpiredBatchException, PaymentException, SQLException {

        Session.requireAccess(RoleAccess.BILLING);

        if (cartItems == null || cartItems.isEmpty()) {
            throw new InvalidInputException("Cart is empty. Add at least one medicine before checkout.");
        }

        String cleanName = SalesCheck.checkCustomerName(customerName);
        String cleanPhone = SalesCheck.checkCustomerPhone(customerPhone);
        double discountPercent = SalesCheck.checkDiscountPercent(rawDiscountPercent);
        String cleanNotes = SalesCheck.checkNotes(notes);
        PaymentMethod method = paymentMethod != null ? paymentMethod : PaymentMethod.CASH;

        boolean hasRx = false;
        for (SaleItem item : cartItems) {
            if (item.getQuantity() <= 0) {
                throw new InvalidInputException("Invalid quantity for " + item.getMedicineName() + ".");
            }
            if (item.isPrescriptionRequired()) {
                hasRx = true;
            }
        }
        String cleanRxRef = SalesCheck.checkPrescriptionRef(hasRx, prescriptionRef);

        User currentUser = Session.getCurrentUser();
        Invoice invoice = new Invoice(
                "",
                cleanName,
                cleanPhone,
                cleanRxRef,
                currentUser.getUserId(),
                currentUser.getUsername(),
                discountPercent,
                cleanNotes
        );
        invoice.setItems(cartItems);
        invoice.recalculateTotals();

        double netTotal = invoice.getNetTotal();
        double tendered = SalesCheck.checkPaymentAmount(rawAmountTendered, allowPartial);
        if (!allowPartial && tendered < netTotal) {
            throw new PaymentException(String.format(
                    "Insufficient payment. Net total is LKR %.2f, but tendered amount is LKR %.2f.",
                    netTotal, tendered));
        }

        String cleanRef = "";
        double applied = 0.0;
        double change = 0.0;
        if (tendered > 0) {
            if (method != PaymentMethod.CASH) {
                cleanRef = SalesCheck.checkPaymentReference(method, paymentReference);
                if (tendered > netTotal) {
                    throw new PaymentException(String.format(
                            "%s payment (LKR %.2f) cannot exceed net total (LKR %.2f).",
                            method.getLabel(), tendered, netTotal));
                }
                applied = tendered;
            } else {
                applied = Math.min(tendered, netTotal);
                change = roundMoney(Math.max(0.0, tendered - applied));
            }
        }

        InvoiceStatus status = resolveInvoiceStatus(netTotal, applied);
        invoice.setPaidAmount(applied);
        invoice.setStatus(status);

        Connection conn = null;
        PreparedStatement invStmt = null;
        PreparedStatement itemStmt = null;
        PreparedStatement allocStmt = null;
        PreparedStatement payStmt = null;
        ResultSet invKeys = null;
        ResultSet itemKeys = null;

        try {
            conn = Database.getConnection();
            conn.setAutoCommit(false);

            String invoiceNo = generateNextInvoiceNo(conn);
            if (isInvoiceNoTaken(conn, invoiceNo)) {
                throw new DuplicateInvoiceException("Invoice number " + invoiceNo + " already exists.");
            }
            invoice.setInvoiceNo(invoiceNo);

            String invSql = "INSERT INTO invoices "
                    + "(invoice_no, customer_name, customer_phone, prescription_ref, cashier_id, cashier_username, "
                    + "subtotal, discount_percent, discount_amount, net_total, paid_amount, status, notes, created_at) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
            invStmt = conn.prepareStatement(invSql, Statement.RETURN_GENERATED_KEYS);
            invStmt.setString(1, invoiceNo);
            invStmt.setString(2, cleanName);
            invStmt.setString(3, cleanPhone.isEmpty() ? null : cleanPhone);
            invStmt.setString(4, cleanRxRef.isEmpty() ? null : cleanRxRef);
            invStmt.setInt(5, currentUser.getUserId());
            invStmt.setString(6, currentUser.getUsername());
            invStmt.setDouble(7, invoice.getSubtotal());
            invStmt.setDouble(8, invoice.getDiscountPercent());
            invStmt.setDouble(9, invoice.getDiscountAmount());
            invStmt.setDouble(10, netTotal);
            invStmt.setDouble(11, applied);
            invStmt.setString(12, status.name());
            invStmt.setString(13, cleanNotes.isEmpty() ? null : cleanNotes);
            invStmt.setTimestamp(14, Timestamp.valueOf(invoice.getCreatedAt()));
            invStmt.executeUpdate();

            invKeys = invStmt.getGeneratedKeys();
            if (!invKeys.next()) {
                throw new SQLException("Failed to obtain generated invoice ID.");
            }
            int invoiceId = invKeys.getInt(1);
            invoice.setInvoiceId(invoiceId);

            String itemSql = "INSERT INTO invoice_items "
                    + "(invoice_id, medicine_id, medicine_code, medicine_name, unit_price, quantity, line_total) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?)";
            itemStmt = conn.prepareStatement(itemSql, Statement.RETURN_GENERATED_KEYS);

            String allocSql = "INSERT INTO invoice_item_batches "
                    + "(item_id, batch_id, batch_no, quantity_deducted) VALUES (?, ?, ?, ?)";
            allocStmt = conn.prepareStatement(allocSql);

            for (SaleItem item : invoice.getItems()) {
                // Deduct stock inside this transaction using Member 2's StockOperations
                HashMap<Integer, Integer> usedBatches;
                if (item.isAutoFefo()) {
                    usedBatches = inventoryManager.deductStockFefo(conn, item.getMedicineId(), item.getQuantity());
                } else {
                    inventoryManager.deductBatchStock(conn, item.getRequestedBatchId(), item.getQuantity());
                    usedBatches = new HashMap<>();
                    usedBatches.put(item.getRequestedBatchId(), item.getQuantity());
                }

                itemStmt.setInt(1, invoiceId);
                itemStmt.setInt(2, item.getMedicineId());
                itemStmt.setString(3, item.getMedicineCode());
                itemStmt.setString(4, item.getMedicineName());
                itemStmt.setDouble(5, item.getUnitPrice());
                itemStmt.setInt(6, item.getQuantity());
                itemStmt.setDouble(7, item.getLineTotal());
                itemStmt.executeUpdate();

                itemKeys = itemStmt.getGeneratedKeys();
                if (!itemKeys.next()) {
                    throw new SQLException("Failed to obtain generated invoice item ID.");
                }
                int itemId = itemKeys.getInt(1);
                itemKeys.close();
                itemKeys = null;

                item.setItemId(itemId);
                item.setInvoiceId(invoiceId);
                item.setBatchAllocations(new ArrayList<>());

                for (Map.Entry<Integer, Integer> entry : usedBatches.entrySet()) {
                    int batchId = entry.getKey();
                    int qtyDeducted = entry.getValue();
                    String batchNo = lookupBatchNo(conn, batchId);

                    allocStmt.setInt(1, itemId);
                    allocStmt.setInt(2, batchId);
                    allocStmt.setString(3, batchNo);
                    allocStmt.setInt(4, qtyDeducted);
                    allocStmt.executeUpdate();

                    item.addBatchAllocation(new SaleItemBatch(0, itemId, batchId, batchNo, qtyDeducted));
                }
            }

            if (applied > 0) {
                Payment payment = Payment.create(
                        0, invoiceId, method, tendered, applied, change,
                        cleanRef.isEmpty() ? null : cleanRef,
                        currentUser.getUsername(), LocalDateTime.now()
                );

                String paySql = "INSERT INTO payments "
                        + "(invoice_id, payment_method, amount_tendered, amount_applied, change_given, "
                        + "reference_no, received_by, paid_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
                payStmt = conn.prepareStatement(paySql, Statement.RETURN_GENERATED_KEYS);
                payStmt.setInt(1, invoiceId);
                payStmt.setString(2, method.name());
                payStmt.setDouble(3, tendered);
                payStmt.setDouble(4, applied);
                payStmt.setDouble(5, change);
                payStmt.setString(6, cleanRef.isEmpty() ? null : cleanRef);
                payStmt.setString(7, currentUser.getUsername());
                payStmt.setTimestamp(8, Timestamp.valueOf(payment.getPaidAt()));
                payStmt.executeUpdate();

                ResultSet payKeys = payStmt.getGeneratedKeys();
                try {
                    if (payKeys.next()) {
                        payment.setPaymentId(payKeys.getInt(1));
                    }
                } finally {
                    Database.close(null, null, payKeys);
                }
                invoice.addPayment(payment);
            }

            conn.commit();

            ActivityLog.record(currentUser.getUsername(), String.format(
                    "Created invoice %s for %s (Net: LKR %.2f, Status: %s)",
                    invoiceNo, cleanName, netTotal, status.name()));
            return invoice;
        } catch (SQLException | InvalidInputException | InsufficientStockException
                | ExpiredBatchException | PaymentException | DuplicateInvoiceException ex) {
            rollbackQuietly(conn);
            throw ex;
        } finally {
            restoreAutoCommitQuietly(conn);
            Database.close(null, null, invKeys);
            Database.close(null, null, itemKeys);
            Database.close(null, payStmt, null);
            Database.close(null, allocStmt, null);
            Database.close(null, itemStmt, null);
            Database.close(conn, invStmt, null);
        }
    }

    @Override
    public ArrayList<Invoice> getAllInvoices() throws AccessDeniedException, SQLException {
        Session.requireAccess(RoleAccess.BILLING);

        ArrayList<Invoice> invoices = new ArrayList<>();
        HashMap<Integer, ArrayList<Payment>> paymentsByInvoice = new HashMap<>();

        Connection conn = null;
        PreparedStatement invStmt = null;
        ResultSet invRs = null;

        try {
            conn = Database.getConnection();

            for (Payment payment : loadAllPayments(conn)) {
                paymentsByInvoice.computeIfAbsent(payment.getInvoiceId(), k -> new ArrayList<>()).add(payment);
            }

            String sql = "SELECT i.*, "
                    + "(SELECT COUNT(*) FROM invoice_items ii WHERE ii.invoice_id = i.invoice_id) AS item_count "
                    + "FROM invoices i "
                    + "ORDER BY i.created_at DESC, i.invoice_id DESC";
            invStmt = conn.prepareStatement(sql);
            invRs = invStmt.executeQuery();

            while (invRs.next()) {
                Invoice invoice = readInvoiceRow(invRs);
                invoice.setPayments(paymentsByInvoice.get(invoice.getInvoiceId()));
                invoices.add(invoice);
            }
        } finally {
            Database.close(conn, invStmt, invRs);
        }
        return invoices;
    }

    // Method overloading #1: keyword search only
    @Override
    public ArrayList<Invoice> findInvoices(String keyword) throws AccessDeniedException, SQLException {
        return findInvoices(keyword, null, null, null, null);
    }

    // Method overloading #2: keyword + status + payment method + date range filter
    @Override
    public ArrayList<Invoice> findInvoices(String keyword, InvoiceStatus status, PaymentMethod method,
                                           LocalDate fromDate, LocalDate toDate)
            throws AccessDeniedException, SQLException {

        String query = SalesCheck.cleanText(keyword).toLowerCase();
        ArrayList<Invoice> all = getAllInvoices();
        ArrayList<Invoice> matches = new ArrayList<>();

        for (Invoice inv : all) {
            boolean textOk = query.isEmpty()
                    || inv.getInvoiceNo().toLowerCase().contains(query)
                    || inv.getCustomerName().toLowerCase().contains(query)
                    || (inv.getCustomerPhone() != null && inv.getCustomerPhone().toLowerCase().contains(query))
                    || inv.getCashierUsername().toLowerCase().contains(query)
                    || (inv.getPrescriptionRef() != null && inv.getPrescriptionRef().toLowerCase().contains(query));

            boolean statusOk = status == null || inv.getStatus() == status;
            boolean methodOk = method == null || hasPaymentMethod(inv, method);

            LocalDate invDate = inv.getCreatedAt() != null ? inv.getCreatedAt().toLocalDate() : null;
            boolean fromOk = fromDate == null || (invDate != null && !invDate.isBefore(fromDate));
            boolean toOk = toDate == null || (invDate != null && !invDate.isAfter(toDate));

            if (textOk && statusOk && methodOk && fromOk && toOk) {
                matches.add(inv);
            }
        }
        return matches;
    }

    @Override
    public Invoice getInvoiceDetails(int invoiceId)
            throws AccessDeniedException, InvalidInputException, SQLException {

        Session.requireAccess(RoleAccess.BILLING);

        Connection conn = null;
        try {
            conn = Database.getConnection();
            Invoice invoice = loadFullInvoice(conn, invoiceId);
            if (invoice == null) {
                throw new InvalidInputException("Selected invoice was not found.");
            }
            return invoice;
        } finally {
            Database.close(conn, null, null);
        }
    }

    @Override
    public Payment recordPayment(int invoiceId, PaymentMethod method, String rawTendered, String referenceNo)
            throws AccessDeniedException, InvalidInputException, PaymentException, SQLException {

        Session.requireAccess(RoleAccess.BILLING);

        PaymentMethod safeMethod = method != null ? method : PaymentMethod.CASH;
        double tendered = SalesCheck.checkPaymentAmount(rawTendered, false);
        String cleanRef = safeMethod == PaymentMethod.CASH
                ? ""
                : SalesCheck.checkPaymentReference(safeMethod, referenceNo);

        Connection conn = null;
        PreparedStatement payStmt = null;
        PreparedStatement updStmt = null;
        ResultSet keys = null;

        try {
            conn = Database.getConnection();
            conn.setAutoCommit(false);

            Invoice invoice = findInvoiceById(conn, invoiceId);
            if (invoice == null) {
                throw new InvalidInputException("Selected invoice was not found.");
            }
            if (invoice.getStatus() == InvoiceStatus.VOIDED) {
                throw new PaymentException("Cannot record payment on voided invoice " + invoice.getInvoiceNo() + ".");
            }

            double balanceDue = invoice.getBalanceDue();
            if (invoice.getStatus() == InvoiceStatus.PAID || balanceDue <= 0) {
                throw new PaymentException("Invoice " + invoice.getInvoiceNo() + " is already paid in full.");
            }

            double applied;
            double change;
            if (safeMethod != PaymentMethod.CASH) {
                if (tendered > balanceDue) {
                    throw new PaymentException(String.format(
                            "%s amount (LKR %.2f) cannot exceed remaining balance (LKR %.2f).",
                            safeMethod.getLabel(), tendered, balanceDue));
                }
                applied = tendered;
                change = 0.0;
            } else {
                applied = Math.min(tendered, balanceDue);
                change = roundMoney(Math.max(0.0, tendered - applied));
            }

            double newPaidAmount = roundMoney(invoice.getPaidAmount() + applied);
            InvoiceStatus newStatus = resolveInvoiceStatus(invoice.getNetTotal(), newPaidAmount);
            String staff = currentUsername();
            LocalDateTime now = LocalDateTime.now();

            String paySql = "INSERT INTO payments "
                    + "(invoice_id, payment_method, amount_tendered, amount_applied, change_given, "
                    + "reference_no, received_by, paid_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
            payStmt = conn.prepareStatement(paySql, Statement.RETURN_GENERATED_KEYS);
            payStmt.setInt(1, invoiceId);
            payStmt.setString(2, safeMethod.name());
            payStmt.setDouble(3, tendered);
            payStmt.setDouble(4, applied);
            payStmt.setDouble(5, change);
            payStmt.setString(6, cleanRef.isEmpty() ? null : cleanRef);
            payStmt.setString(7, staff);
            payStmt.setTimestamp(8, Timestamp.valueOf(now));
            payStmt.executeUpdate();

            keys = payStmt.getGeneratedKeys();
            int paymentId = keys.next() ? keys.getInt(1) : 0;

            updStmt = conn.prepareStatement("UPDATE invoices SET paid_amount = ?, status = ? WHERE invoice_id = ?");
            updStmt.setDouble(1, newPaidAmount);
            updStmt.setString(2, newStatus.name());
            updStmt.setInt(3, invoiceId);
            updStmt.executeUpdate();

            conn.commit();

            ActivityLog.record(staff, String.format(
                    "Recorded %s payment of LKR %.2f for %s (New status: %s)",
                    safeMethod.getLabel(), applied, invoice.getInvoiceNo(), newStatus.name()));

            return Payment.create(paymentId, invoiceId, safeMethod, tendered, applied, change,
                    cleanRef.isEmpty() ? null : cleanRef, staff, now);
        } catch (SQLException | InvalidInputException | PaymentException ex) {
            rollbackQuietly(conn);
            throw ex;
        } finally {
            restoreAutoCommitQuietly(conn);
            Database.close(null, null, keys);
            Database.close(null, updStmt, null);
            Database.close(conn, payStmt, null);
        }
    }

    @Override
    public void voidInvoice(int invoiceId, String reason)
            throws AccessDeniedException, InvalidInputException, PaymentException, SQLException {

        Session.requireAccess(RoleAccess.BILLING);
        String cleanReason = SalesCheck.checkVoidReason(reason);

        Connection conn = null;
        PreparedStatement restoreStmt = null;
        PreparedStatement adjStmt = null;
        PreparedStatement voidStmt = null;

        try {
            conn = Database.getConnection();
            conn.setAutoCommit(false);

            Invoice invoice = loadFullInvoice(conn, invoiceId);
            if (invoice == null) {
                throw new InvalidInputException("Selected invoice was not found.");
            }
            if (invoice.getStatus() == InvoiceStatus.VOIDED) {
                throw new PaymentException("Invoice " + invoice.getInvoiceNo() + " is already voided.");
            }

            String staff = currentUsername();
            LocalDateTime now = LocalDateTime.now();

            restoreStmt = conn.prepareStatement(
                    "UPDATE medicine_batches SET quantity = quantity + ? WHERE batch_id = ?");
            adjStmt = conn.prepareStatement(
                    "INSERT INTO stock_adjustments (batch_id, medicine_id, quantity_change, reason, adjusted_by, adjusted_at) "
                            + "VALUES (?, ?, ?, ?, ?, ?)");

            String adjReason = "Voided invoice " + invoice.getInvoiceNo() + ": " + cleanReason;
            if (adjReason.length() > 200) {
                adjReason = adjReason.substring(0, 200);
            }

            for (SaleItem item : invoice.getItems()) {
                for (SaleItemBatch alloc : item.getBatchAllocations()) {
                    restoreStmt.setInt(1, alloc.getQuantityDeducted());
                    restoreStmt.setInt(2, alloc.getBatchId());
                    restoreStmt.executeUpdate();

                    adjStmt.setInt(1, alloc.getBatchId());
                    adjStmt.setInt(2, item.getMedicineId());
                    adjStmt.setInt(3, alloc.getQuantityDeducted());
                    adjStmt.setString(4, adjReason);
                    adjStmt.setString(5, staff);
                    adjStmt.setTimestamp(6, Timestamp.valueOf(now));
                    adjStmt.executeUpdate();
                }
            }

            voidStmt = conn.prepareStatement(
                    "UPDATE invoices SET status = 'VOIDED', void_reason = ?, voided_at = ?, voided_by = ? "
                            + "WHERE invoice_id = ?");
            voidStmt.setString(1, cleanReason);
            voidStmt.setTimestamp(2, Timestamp.valueOf(now));
            voidStmt.setString(3, staff);
            voidStmt.setInt(4, invoiceId);
            voidStmt.executeUpdate();

            conn.commit();

            ActivityLog.record(staff, "Voided invoice " + invoice.getInvoiceNo() + " (" + cleanReason + ")");
        } catch (SQLException | InvalidInputException | PaymentException ex) {
            rollbackQuietly(conn);
            throw ex;
        } finally {
            restoreAutoCommitQuietly(conn);
            Database.close(null, voidStmt, null);
            Database.close(null, adjStmt, null);
            Database.close(conn, restoreStmt, null);
        }
    }

    // Summarizes collected payments per payment method across non-voided invoices using a HashMap
    public HashMap<PaymentMethod, Double> summarizeSalesByPaymentMethod(ArrayList<Invoice> invoices) {
        HashMap<PaymentMethod, Double> totals = new HashMap<>();
        for (PaymentMethod method : PaymentMethod.values()) {
            totals.put(method, 0.0);
        }
        if (invoices == null) {
            return totals;
        }
        for (Invoice inv : invoices) {
            if (inv.getStatus() == InvoiceStatus.VOIDED) {
                continue;
            }
            for (Payment p : inv.getPayments()) {
                double current = totals.getOrDefault(p.getPaymentMethod(), 0.0);
                totals.put(p.getPaymentMethod(), roundMoney(current + p.getAmountApplied()));
            }
        }
        return totals;
    }

    // Builds the formatted plain-text receipt shared by the Receipt Dialog and file exporter
    public String buildReceiptText(Invoice invoice) {
        StringBuilder sb = new StringBuilder();
        sb.append("============================================================\n");
        sb.append("               PHARMACARE PHARMACY - TAX INVOICE          \n");
        sb.append("============================================================\n");
        sb.append(String.format("Invoice No   : %s\n", invoice.getInvoiceNo()));
        sb.append(String.format("Date & Time  : %s\n",
                invoice.getCreatedAt() != null ? invoice.getCreatedAt().format(DISPLAY_TIME_FORMAT) : "-"));
        sb.append(String.format("Cashier      : %s\n", invoice.getCashierUsername()));
        sb.append(String.format("Customer     : %s\n", invoice.getCustomerName()));
        if (invoice.getCustomerPhone() != null && !invoice.getCustomerPhone().isEmpty()) {
            sb.append(String.format("Phone        : %s\n", invoice.getCustomerPhone()));
        }
        if (invoice.getPrescriptionRef() != null && !invoice.getPrescriptionRef().isEmpty()) {
            sb.append(String.format("Prescription : %s\n", invoice.getPrescriptionRef()));
        }
        sb.append(String.format("Status       : %s\n", invoice.getStatus().getLabel().toUpperCase()));
        sb.append("------------------------------------------------------------\n");
        sb.append(String.format("%-26s %5s %10s %12s\n", "Item / Batch", "Qty", "Price", "Total"));
        sb.append("------------------------------------------------------------\n");

        for (SaleItem item : invoice.getItems()) {
            String label = item.getMedicineCode() + " " + item.getMedicineName();
            if (label.length() > 26) {
                label = label.substring(0, 23) + "...";
            }
            sb.append(String.format("%-26s %5d %10.2f %12.2f\n",
                    label, item.getQuantity(), item.getUnitPrice(), item.getLineTotal()));
            if (!item.getBatchAllocations().isEmpty()) {
                sb.append("   Batches: ").append(item.getBatchSummary()).append("\n");
            }
        }

        sb.append("------------------------------------------------------------\n");
        sb.append(String.format("%-43s LKR %10.2f\n", "Subtotal:", invoice.getSubtotal()));
        if (invoice.getDiscountAmount() > 0) {
            sb.append(String.format("%-43s LKR %10.2f\n",
                    String.format("Discount (%.1f%%):", invoice.getDiscountPercent()),
                    -invoice.getDiscountAmount()));
        }
        sb.append(String.format("%-43s LKR %10.2f\n", "NET TOTAL:", invoice.getNetTotal()));
        sb.append(String.format("%-43s LKR %10.2f\n", "Paid Amount:", invoice.getPaidAmount()));
        sb.append(String.format("%-43s LKR %10.2f\n", "Balance Due:", invoice.getBalanceDue()));

        if (!invoice.getPayments().isEmpty()) {
            sb.append("------------------------------------------------------------\n");
            sb.append("Payments:\n");
            for (Payment p : invoice.getPayments()) {
                String paidTime = p.getPaidAt() != null ? p.getPaidAt().format(DISPLAY_TIME_FORMAT) : "";
                sb.append("  - ").append(p.getPaymentSummary());
                if (!paidTime.isEmpty()) {
                    sb.append(" [").append(paidTime).append("]");
                }
                sb.append("\n");
            }
        }

        if (invoice.getNotes() != null && !invoice.getNotes().isEmpty()) {
            sb.append("------------------------------------------------------------\n");
            sb.append("Notes: ").append(invoice.getNotes()).append("\n");
        }

        if (invoice.getStatus() == InvoiceStatus.VOIDED) {
            sb.append("------------------------------------------------------------\n");
            sb.append("*** THIS INVOICE HAS BEEN VOIDED ***\n");
            sb.append("Voided By : ").append(invoice.getVoidedBy() != null ? invoice.getVoidedBy() : "-").append("\n");
            sb.append("Reason    : ").append(invoice.getVoidReason() != null ? invoice.getVoidReason() : "-").append("\n");
        }

        sb.append("============================================================\n");
        sb.append("          Thank you for choosing PharmaCare Pharmacy!       \n");
        sb.append("============================================================\n");
        return sb.toString();
    }

    // Exports an invoice receipt as a text file in exports/
    public File exportReceiptToFile(Invoice invoice) throws IOException {
        File folder = new File(EXPORT_FOLDER);
        if (!folder.exists()) {
            folder.mkdirs();
        }

        String stamp = LocalDateTime.now().format(FILE_TIME_FORMAT);
        File file = new File(folder, "receipt_" + invoice.getInvoiceNo() + "_" + stamp + ".txt");

        BufferedWriter writer = null;
        try {
            writer = new BufferedWriter(new FileWriter(file));
            writer.write(buildReceiptText(invoice));
            ActivityLog.record(currentUsername(), "Exported receipt " + invoice.getInvoiceNo() + " to " + file.getPath());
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

    // --- Private JDBC and helper methods ---

    private InvoiceStatus resolveInvoiceStatus(double netTotal, double paidAmount) {
        if (paidAmount <= 0.0) {
            return InvoiceStatus.PENDING;
        }
        if (paidAmount + 0.001 >= netTotal) {
            return InvoiceStatus.PAID;
        }
        return InvoiceStatus.PARTIAL;
    }

    private boolean hasPaymentMethod(Invoice invoice, PaymentMethod method) {
        for (Payment p : invoice.getPayments()) {
            if (p.getPaymentMethod() == method) {
                return true;
            }
        }
        return false;
    }

    private String generateNextInvoiceNo(Connection conn) throws SQLException {
        int year = LocalDate.now().getYear();
        String prefix = "INV-" + year + "-";
        PreparedStatement stmt = null;
        ResultSet rs = null;

        try {
            stmt = conn.prepareStatement("SELECT invoice_no FROM invoices WHERE invoice_no LIKE ? ORDER BY invoice_id DESC LIMIT 1");
            stmt.setString(1, prefix + "%");
            rs = stmt.executeQuery();

            int nextSeq = 1;
            if (rs.next()) {
                String lastNo = rs.getString("invoice_no");
                String suffix = lastNo.substring(prefix.length());
                try {
                    nextSeq = Integer.parseInt(suffix) + 1;
                } catch (NumberFormatException ignored) {
                    nextSeq = countInvoices(conn) + 1;
                }
            }
            return prefix + String.format("%04d", nextSeq);
        } finally {
            Database.close(null, stmt, rs);
        }
    }

    private int countInvoices(Connection conn) throws SQLException {
        PreparedStatement stmt = null;
        ResultSet rs = null;
        try {
            stmt = conn.prepareStatement("SELECT COUNT(*) FROM invoices");
            rs = stmt.executeQuery();
            return rs.next() ? rs.getInt(1) : 0;
        } finally {
            Database.close(null, stmt, rs);
        }
    }

    private boolean isInvoiceNoTaken(Connection conn, String invoiceNo) throws SQLException {
        PreparedStatement stmt = null;
        ResultSet rs = null;
        try {
            stmt = conn.prepareStatement("SELECT COUNT(*) FROM invoices WHERE invoice_no = ?");
            stmt.setString(1, invoiceNo);
            rs = stmt.executeQuery();
            return rs.next() && rs.getInt(1) > 0;
        } finally {
            Database.close(null, stmt, rs);
        }
    }

    private String lookupBatchNo(Connection conn, int batchId) throws SQLException {
        PreparedStatement stmt = null;
        ResultSet rs = null;
        try {
            stmt = conn.prepareStatement("SELECT batch_no FROM medicine_batches WHERE batch_id = ?");
            stmt.setInt(1, batchId);
            rs = stmt.executeQuery();
            return rs.next() ? rs.getString("batch_no") : "BATCH-" + batchId;
        } finally {
            Database.close(null, stmt, rs);
        }
    }

    private Invoice findInvoiceById(Connection conn, int invoiceId) throws SQLException {
        PreparedStatement stmt = null;
        ResultSet rs = null;
        try {
            String sql = "SELECT i.*, "
                    + "(SELECT COUNT(*) FROM invoice_items ii WHERE ii.invoice_id = i.invoice_id) AS item_count "
                    + "FROM invoices i WHERE i.invoice_id = ?";
            stmt = conn.prepareStatement(sql);
            stmt.setInt(1, invoiceId);
            rs = stmt.executeQuery();
            return rs.next() ? readInvoiceRow(rs) : null;
        } finally {
            Database.close(null, stmt, rs);
        }
    }

    private Invoice loadFullInvoice(Connection conn, int invoiceId) throws SQLException {
        Invoice invoice = findInvoiceById(conn, invoiceId);
        if (invoice == null) {
            return null;
        }
        invoice.setItems(loadItemsForInvoice(conn, invoiceId));
        invoice.setPayments(loadPaymentsForInvoice(conn, invoiceId));
        return invoice;
    }

    private ArrayList<SaleItem> loadItemsForInvoice(Connection conn, int invoiceId) throws SQLException {
        ArrayList<SaleItem> items = new ArrayList<>();
        HashMap<Integer, ArrayList<SaleItemBatch>> allocsByItem = loadBatchAllocationsForInvoice(conn, invoiceId);

        PreparedStatement stmt = null;
        ResultSet rs = null;
        try {
            String sql = "SELECT ii.*, m.prescription_required "
                    + "FROM invoice_items ii "
                    + "JOIN medicines m ON ii.medicine_id = m.medicine_id "
                    + "WHERE ii.invoice_id = ? ORDER BY ii.item_id ASC";
            stmt = conn.prepareStatement(sql);
            stmt.setInt(1, invoiceId);
            rs = stmt.executeQuery();

            while (rs.next()) {
                int itemId = rs.getInt("item_id");
                SaleItem item = new SaleItem(
                        itemId,
                        rs.getInt("invoice_id"),
                        rs.getInt("medicine_id"),
                        rs.getString("medicine_code"),
                        rs.getString("medicine_name"),
                        rs.getBoolean("prescription_required"),
                        rs.getDouble("unit_price"),
                        rs.getInt("quantity"),
                        0,
                        ""
                );
                item.setBatchAllocations(allocsByItem.get(itemId));
                items.add(item);
            }
        } finally {
            Database.close(null, stmt, rs);
        }
        return items;
    }

    private HashMap<Integer, ArrayList<SaleItemBatch>> loadBatchAllocationsForInvoice(Connection conn, int invoiceId)
            throws SQLException {
        HashMap<Integer, ArrayList<SaleItemBatch>> map = new HashMap<>();
        PreparedStatement stmt = null;
        ResultSet rs = null;
        try {
            String sql = "SELECT ib.* FROM invoice_item_batches ib "
                    + "JOIN invoice_items ii ON ib.item_id = ii.item_id "
                    + "WHERE ii.invoice_id = ? ORDER BY ib.allocation_id ASC";
            stmt = conn.prepareStatement(sql);
            stmt.setInt(1, invoiceId);
            rs = stmt.executeQuery();

            while (rs.next()) {
                SaleItemBatch alloc = new SaleItemBatch(
                        rs.getInt("allocation_id"),
                        rs.getInt("item_id"),
                        rs.getInt("batch_id"),
                        rs.getString("batch_no"),
                        rs.getInt("quantity_deducted")
                );
                map.computeIfAbsent(alloc.getItemId(), k -> new ArrayList<>()).add(alloc);
            }
        } finally {
            Database.close(null, stmt, rs);
        }
        return map;
    }

    private ArrayList<Payment> loadAllPayments(Connection conn) throws SQLException {
        ArrayList<Payment> list = new ArrayList<>();
        PreparedStatement stmt = null;
        ResultSet rs = null;
        try {
            stmt = conn.prepareStatement("SELECT * FROM payments ORDER BY paid_at ASC, payment_id ASC");
            rs = stmt.executeQuery();
            while (rs.next()) {
                list.add(readPaymentRow(rs));
            }
        } finally {
            Database.close(null, stmt, rs);
        }
        return list;
    }

    private ArrayList<Payment> loadPaymentsForInvoice(Connection conn, int invoiceId) throws SQLException {
        ArrayList<Payment> list = new ArrayList<>();
        PreparedStatement stmt = null;
        ResultSet rs = null;
        try {
            stmt = conn.prepareStatement("SELECT * FROM payments WHERE invoice_id = ? ORDER BY paid_at ASC, payment_id ASC");
            stmt.setInt(1, invoiceId);
            rs = stmt.executeQuery();
            while (rs.next()) {
                list.add(readPaymentRow(rs));
            }
        } finally {
            Database.close(null, stmt, rs);
        }
        return list;
    }

    private Invoice readInvoiceRow(ResultSet rs) throws SQLException {
        Timestamp createdTs = rs.getTimestamp("created_at");
        Timestamp voidedTs = rs.getTimestamp("voided_at");
        return new Invoice(
                rs.getInt("invoice_id"),
                rs.getString("invoice_no"),
                rs.getString("customer_name"),
                rs.getString("customer_phone"),
                rs.getString("prescription_ref"),
                rs.getInt("cashier_id"),
                rs.getString("cashier_username"),
                rs.getDouble("subtotal"),
                rs.getDouble("discount_percent"),
                rs.getDouble("discount_amount"),
                rs.getDouble("net_total"),
                rs.getDouble("paid_amount"),
                InvoiceStatus.fromText(rs.getString("status")),
                rs.getString("notes"),
                rs.getString("void_reason"),
                createdTs != null ? createdTs.toLocalDateTime() : LocalDateTime.now(),
                voidedTs != null ? voidedTs.toLocalDateTime() : null,
                rs.getString("voided_by"),
                rs.getInt("item_count")
        );
    }

    private Payment readPaymentRow(ResultSet rs) throws SQLException {
        Timestamp paidTs = rs.getTimestamp("paid_at");
        return Payment.create(
                rs.getInt("payment_id"),
                rs.getInt("invoice_id"),
                PaymentMethod.fromText(rs.getString("payment_method")),
                rs.getDouble("amount_tendered"),
                rs.getDouble("amount_applied"),
                rs.getDouble("change_given"),
                rs.getString("reference_no"),
                rs.getString("received_by"),
                paidTs != null ? paidTs.toLocalDateTime() : LocalDateTime.now()
        );
    }

    private double roundMoney(double value) {
        return Math.round(value * 100.0) / 100.0;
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
}
