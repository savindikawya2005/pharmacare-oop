package pharmacy.reports;

import pharmacy.auth.ActivityLog;
import pharmacy.auth.RoleAccess;
import pharmacy.auth.Session;
import pharmacy.db.Database;
import pharmacy.error.AccessDeniedException;
import pharmacy.error.DuplicateReportException;
import pharmacy.error.InvalidInputException;
import pharmacy.error.ReportGenerationException;
import pharmacy.model.*;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;

// Generates Sales/Inventory/Purchase reports, Dashboard KPIs, TXT/CSV exports, and saved presets (Member 6).
public class ReportManager implements ReportOperations {

    private static final String EXPORT_FOLDER = "exports";
    private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
    private static final int NEAR_EXPIRY_DAYS = 30;

    @FunctionalInterface
    private interface ConnTask<T> {
        T run(Connection conn) throws Exception;
    }

    @FunctionalInterface
    private interface ResultHandler {
        void handle(ResultSet rs) throws SQLException;
    }

    // Supplier dropdown item used by PurchaseReportPanel.
    public static class SupplierOption {
        private final int supplierId;
        private final String label;

        public SupplierOption(int supplierId, String label) {
            this.supplierId = supplierId;
            this.label = label;
        }

        public int getSupplierId() {
            return supplierId;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    // --- Dashboard Overview ---

    @Override
    public DashboardStats loadDashboardStats(LocalDate startDate, LocalDate endDate)
            throws AccessDeniedException, InvalidInputException, SQLException {
        Session.requireAccess(RoleAccess.REPORTS);
        ReportCheck.checkDateRange(startDate, endDate);

        return withConnection(conn -> {
            DashboardStats stats = new DashboardStats();
            stats.setStartDate(startDate);
            stats.setEndDate(endDate);

            fillSalesStats(stats, buildSalesReport(conn, startDate, endDate, "ALL", "ALL", ""));
            fillInventoryStats(stats, buildInventoryReport(conn, "ALL", "ALL", NEAR_EXPIRY_DAYS, ""));
            fillPurchaseStats(conn, stats, buildPurchaseReport(conn, null, null, "ALL", 0, ""), startDate, endDate);
            loadPeopleAndRxStats(conn, stats);
            return stats;
        });
    }

    // --- Sales, Inventory & Purchase Reports (Overloaded Signatures) ---

    @Override
    public SalesReport generateSalesReport(LocalDate startDate, LocalDate endDate)
            throws AccessDeniedException, InvalidInputException, SQLException {
        return generateSalesReport(startDate, endDate, "ALL", "ALL", "");
    }

    @Override
    public SalesReport generateSalesReport(LocalDate startDate, LocalDate endDate, String statusFilter,
                                           String paymentMethodFilter, String keyword)
            throws AccessDeniedException, InvalidInputException, SQLException {
        Session.requireAccess(RoleAccess.REPORTS);
        ReportCheck.checkDateRange(startDate, endDate);

        return withConnection(conn -> {
            SalesReport report = buildSalesReport(conn, startDate, endDate, statusFilter, paymentMethodFilter, keyword);
            ActivityLog.record(currentUsername(), "Generated Sales Report (" + report.getTotalInvoices() + " invoices)");
            return report;
        });
    }

    @Override
    public InventoryReport generateInventoryReport()
            throws AccessDeniedException, InvalidInputException, SQLException {
        return generateInventoryReport("ALL", "ALL", NEAR_EXPIRY_DAYS, "");
    }

    @Override
    public InventoryReport generateInventoryReport(String categoryFilter, String healthFilter,
                                                   int expiryWindowDays, String keyword)
            throws AccessDeniedException, InvalidInputException, SQLException {
        Session.requireAccess(RoleAccess.REPORTS);
        if (expiryWindowDays < 1 || expiryWindowDays > 365) {
            throw new InvalidInputException("Expiry warning window must be between 1 and 365 days.");
        }

        return withConnection(conn -> {
            InventoryReport report = buildInventoryReport(conn, categoryFilter, healthFilter, expiryWindowDays, keyword);
            ActivityLog.record(currentUsername(), "Generated Inventory Report (" + report.getTotalMedicines() + " medicines)");
            return report;
        });
    }

    @Override
    public PurchaseReport generatePurchaseReport(LocalDate startDate, LocalDate endDate)
            throws AccessDeniedException, InvalidInputException, SQLException {
        return generatePurchaseReport(startDate, endDate, "ALL", 0, "");
    }

    @Override
    public PurchaseReport generatePurchaseReport(LocalDate startDate, LocalDate endDate, String statusFilter,
                                                 int supplierId, String keyword)
            throws AccessDeniedException, InvalidInputException, SQLException {
        Session.requireAccess(RoleAccess.REPORTS);
        ReportCheck.checkDateRange(startDate, endDate);

        return withConnection(conn -> {
            PurchaseReport report = buildPurchaseReport(conn, startDate, endDate, statusFilter, supplierId, keyword);
            ActivityLog.record(currentUsername(), "Generated Purchase Report (" + report.getTotalOrders() + " POs)");
            return report;
        });
    }

    // --- File Exports ---

    @Override
    public File exportReportToText(PharmacyReport report)
            throws AccessDeniedException, ReportGenerationException, IOException {
        return writeExportFile(report, false);
    }

    @Override
    public File exportReportToCsv(PharmacyReport report)
            throws AccessDeniedException, ReportGenerationException, IOException {
        return writeExportFile(report, true);
    }

    private File writeExportFile(PharmacyReport report, boolean asCsv)
            throws AccessDeniedException, ReportGenerationException, IOException {
        Session.requireAccess(RoleAccess.REPORTS);
        if (report == null) throw new ReportGenerationException("Generate a report first before exporting.");

        File folder = new File(EXPORT_FOLDER);
        if (!folder.exists()) folder.mkdirs();
        String ext = asCsv ? "csv" : "txt";
        File output = new File(folder, report.getReportType().name().toLowerCase() + "_report_" + nowStamp() + "." + ext);

        BufferedWriter writer = null;
        try {
            writer = new BufferedWriter(new FileWriter(output));
            if (asCsv) {
                writer.write(joinCsvRow(report.getColumnHeaders()));
                writer.newLine();
                for (String[] row : report.getTableRows()) {
                    writer.write(joinCsvRow(row));
                    writer.newLine();
                }
            } else {
                writer.write(report.buildTextSummary());
                writer.newLine();
            }
        } finally {
            if (writer != null) try { writer.close(); } catch (IOException ignored) {}
        }
        ActivityLog.record(currentUsername(), "Exported " + ext.toUpperCase() + " report: " + output.getName());
        return output;
    }

    // --- Saved Report Presets (CRUD + Search/Filter) ---

    @Override
    public SavedReport saveReportPreset(String code, String title, ReportType type, LocalDate dateFrom,
                                        LocalDate dateTo, String filterSummary, String notes)
            throws AccessDeniedException, InvalidInputException, DuplicateReportException, SQLException {
        return saveOrUpdatePreset(0, code, title, type, dateFrom, dateTo, filterSummary, notes);
    }

    @Override
    public void updateReportPreset(int reportId, String code, String title, ReportType type, LocalDate dateFrom,
                                   LocalDate dateTo, String filterSummary, String notes)
            throws AccessDeniedException, InvalidInputException, DuplicateReportException, SQLException {
        if (reportId <= 0) throw new InvalidInputException("Select a saved report preset to update.");
        saveOrUpdatePreset(reportId, code, title, type, dateFrom, dateTo, filterSummary, notes);
    }

    private SavedReport saveOrUpdatePreset(int reportId, String code, String title, ReportType type, LocalDate from,
                                           LocalDate to, String filterSummary, String notes)
            throws AccessDeniedException, InvalidInputException, DuplicateReportException, SQLException {
        Session.requireAccess(RoleAccess.REPORTS);
        String cleanCode = ReportCheck.checkReportCode(code);
        String cleanTitle = ReportCheck.checkTitle(title);
        ReportType safeType = type != null ? type : ReportType.SALES;
        ReportCheck.checkDateRange(from, to);
        String cleanFilter = ReportCheck.checkOptionalText(filterSummary, "Filter summary", 200);
        String cleanNotes = ReportCheck.checkOptionalText(notes, "Notes", 255);
        String user = currentUsername();

        Connection conn = null;
        PreparedStatement stmt = null;
        ResultSet rs = null;
        try {
            conn = Database.getConnection();
            if (queryInt(conn, "SELECT COUNT(*) FROM saved_reports WHERE report_code = ? AND report_id <> ?",
                    cleanCode, reportId) > 0) {
                throw new DuplicateReportException("A saved report preset with code '" + cleanCode + "' already exists.");
            }
            if (reportId == 0) {
                stmt = conn.prepareStatement(
                        "INSERT INTO saved_reports (report_code, title, report_type, date_from, date_to, "
                        + "filter_summary, notes, created_by, active, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 1, ?)",
                        Statement.RETURN_GENERATED_KEYS);
                bindPreset(stmt, cleanCode, cleanTitle, safeType, from, to, cleanFilter, cleanNotes);
                stmt.setString(8, user);
                stmt.setTimestamp(9, Timestamp.valueOf(LocalDateTime.now()));
                stmt.executeUpdate();
                rs = stmt.getGeneratedKeys();
                int newId = rs.next() ? rs.getInt(1) : 0;
                ActivityLog.record(user, "Saved report preset " + cleanCode + " (" + cleanTitle + ")");
                return new SavedReport(newId, cleanCode, cleanTitle, safeType, from, to,
                        cleanFilter, cleanNotes, user, true, LocalDateTime.now(), null);
            }
            stmt = conn.prepareStatement(
                    "UPDATE saved_reports SET report_code=?, title=?, report_type=?, date_from=?, date_to=?, "
                    + "filter_summary=?, notes=? WHERE report_id=?");
            bindPreset(stmt, cleanCode, cleanTitle, safeType, from, to, cleanFilter, cleanNotes);
            stmt.setInt(8, reportId);
            if (stmt.executeUpdate() == 0) throw new InvalidInputException("Selected report preset was not found.");
            ActivityLog.record(user, "Updated report preset " + cleanCode);
            return null;
        } finally {
            Database.close(conn, stmt, rs);
        }
    }

    @Override
    public void setReportPresetActive(int reportId, boolean active)
            throws AccessDeniedException, InvalidInputException, SQLException {
        Session.requireAccess(RoleAccess.REPORTS);
        if (reportId <= 0) throw new InvalidInputException("Select a saved report preset first.");
        runPresetUpdate("UPDATE saved_reports SET active = ? WHERE report_id = ?",
                (active ? "Activated" : "Deactivated") + " report preset ID " + reportId, active, reportId);
    }

    @Override
    public void deleteReportPreset(int reportId)
            throws AccessDeniedException, InvalidInputException, SQLException {
        Session.requireAccess(RoleAccess.REPORTS);
        if (reportId <= 0) throw new InvalidInputException("Select a saved report preset to delete.");
        runPresetUpdate("DELETE FROM saved_reports WHERE report_id = ?",
                "Deleted report preset ID " + reportId, reportId);
    }

    @Override
    public void markPresetRun(int reportId) throws AccessDeniedException, SQLException {
        Session.requireAccess(RoleAccess.REPORTS);
        if (reportId <= 0) return;
        withConnection(conn -> {
            PreparedStatement stmt = null;
            try {
                stmt = prepare(conn, "UPDATE saved_reports SET last_run_at = ? WHERE report_id = ?",
                        Timestamp.valueOf(LocalDateTime.now()), reportId);
                stmt.executeUpdate();
            } finally {
                Database.close(null, stmt, null);
            }
            return null;
        });
    }

    @Override
    public ArrayList<SavedReport> findSavedReports(String keyword) throws AccessDeniedException, SQLException {
        return findSavedReports(keyword, "ALL", "ALL");
    }

    @Override
    public ArrayList<SavedReport> findSavedReports(String keyword, String typeFilter, String statusFilter)
            throws AccessDeniedException, SQLException {
        Session.requireAccess(RoleAccess.REPORTS);
        String type = normalizeFilter(typeFilter);
        String status = normalizeFilter(statusFilter);

        return withConnection(conn -> {
            ArrayList<SavedReport> results = new ArrayList<>();
            StringBuilder sql = new StringBuilder(
                    "SELECT report_id, report_code, title, report_type, date_from, date_to, filter_summary, "
                    + "notes, created_by, active, created_at, last_run_at FROM saved_reports WHERE 1=1 ");
            ArrayList<Object> params = new ArrayList<>();
            if (!"ALL".equals(type)) { sql.append("AND report_type = ? "); params.add(type); }
            if ("ACTIVE".equals(status)) sql.append("AND active = 1 ");
            else if ("INACTIVE".equals(status)) sql.append("AND active = 0 ");
            appendKeywordFilter(sql, params, ReportCheck.cleanText(keyword), "report_code", "title", "COALESCE(notes, '')");
            sql.append("ORDER BY active DESC, report_id DESC");

            runQuery(conn, sql.toString(), rs -> {
                while (rs.next()) {
                    Date df = rs.getDate("date_from"), dt = rs.getDate("date_to");
                    Timestamp cat = rs.getTimestamp("created_at"), lrt = rs.getTimestamp("last_run_at");
                    results.add(new SavedReport(rs.getInt("report_id"), rs.getString("report_code"),
                            rs.getString("title"), ReportType.valueOf(rs.getString("report_type")),
                            df != null ? df.toLocalDate() : null, dt != null ? dt.toLocalDate() : null,
                            rs.getString("filter_summary"), rs.getString("notes"), rs.getString("created_by"),
                            rs.getBoolean("active"), cat != null ? cat.toLocalDateTime() : null,
                            lrt != null ? lrt.toLocalDateTime() : null));
                }
            }, params.toArray());
            return results;
        });
    }

    public ArrayList<SupplierOption> getSupplierFilterOptions() throws AccessDeniedException, SQLException {
        Session.requireAccess(RoleAccess.REPORTS);
        return withConnection(conn -> {
            ArrayList<SupplierOption> list = new ArrayList<>();
            list.add(new SupplierOption(0, "ALL SUPPLIERS"));
            runQuery(conn, "SELECT supplier_id, supplier_code, company_name FROM suppliers ORDER BY company_name ASC", rs -> {
                while (rs.next()) {
                    list.add(new SupplierOption(rs.getInt("supplier_id"),
                            rs.getString("supplier_code") + " - " + rs.getString("company_name")));
                }
            });
            return list;
        });
    }

    // --- Core Report Builders ---

    private SalesReport buildSalesReport(Connection conn, LocalDate start, LocalDate end, String statusFilter,
                                         String methodFilter, String keyword) throws SQLException {
        String status = normalizeFilter(statusFilter), method = normalizeFilter(methodFilter);
        String search = ReportCheck.cleanText(keyword);
        String desc = "Status=" + status + ", Payment=" + method + (search.isEmpty() ? "" : ", Keyword='" + search + "'");
        SalesReport report = new SalesReport("SLS-" + nowStamp(), "Sales & Billing Report", start, end, currentUsername(), desc);

        StringBuilder sql = new StringBuilder(
                "SELECT i.invoice_id, i.invoice_no, i.created_at, i.customer_name, i.cashier_username, "
                + "i.prescription_ref, i.subtotal, i.discount_amount, i.net_total, i.paid_amount, i.status, "
                + "COALESCE((SELECT GROUP_CONCAT(DISTINCT p.payment_method ORDER BY p.payment_method SEPARATOR ', ') "
                + "          FROM payments p WHERE p.invoice_id = i.invoice_id), '-') AS payment_methods "
                + "FROM invoices i WHERE 1=1 ");
        ArrayList<Object> params = new ArrayList<>();
        appendDateRange(sql, params, "DATE(i.created_at)", start, end);
        if (!"ALL".equals(status)) { sql.append("AND i.status = ? "); params.add(status); }
        if (!"ALL".equals(method)) {
            sql.append("AND EXISTS (SELECT 1 FROM payments p2 WHERE p2.invoice_id = i.invoice_id AND p2.payment_method = ?) ");
            params.add(method);
        }
        appendKeywordFilter(sql, params, search, "i.invoice_no", "i.customer_name", "i.cashier_username", "COALESCE(i.prescription_ref, '')");
        sql.append("ORDER BY i.created_at DESC, i.invoice_id DESC");

        ArrayList<SalesReportRow> rows = new ArrayList<>();
        HashMap<String, Double> byCashier = new HashMap<>();
        int[] counts = new int[4]; // paid, partial, pending, voided
        double[] totals = new double[5]; // gross, discounts, net, collected, due

        runQuery(conn, sql.toString(), rs -> {
            while (rs.next()) {
                Timestamp ts = rs.getTimestamp("created_at");
                String st = rs.getString("status"), cashier = rs.getString("cashier_username");
                double sub = rs.getDouble("subtotal"), disc = rs.getDouble("discount_amount");
                double netTotal = rs.getDouble("net_total"), paidAmt = rs.getDouble("paid_amount");

                rows.add(new SalesReportRow(rs.getInt("invoice_id"), rs.getString("invoice_no"),
                        ts != null ? ts.toLocalDateTime() : null, rs.getString("customer_name"), cashier,
                        rs.getString("prescription_ref"), sub, disc, netTotal, paidAmt, st, rs.getString("payment_methods")));

                if ("PAID".equalsIgnoreCase(st)) counts[0]++;
                else if ("PARTIAL".equalsIgnoreCase(st)) counts[1]++;
                else if ("PENDING".equalsIgnoreCase(st)) counts[2]++;
                else if ("VOIDED".equalsIgnoreCase(st)) { counts[3]++; continue; }

                totals[0] += sub;
                totals[1] += disc;
                totals[2] += netTotal;
                totals[3] += paidAmt;
                totals[4] += Math.max(0.0, netTotal - paidAmt);
                byCashier.put(cashier, roundMoney(byCashier.getOrDefault(cashier, 0.0) + netTotal));
            }
        }, params.toArray());

        report.setRows(rows);
        report.setTotalInvoices(rows.size());
        report.setPaidInvoices(counts[0]);
        report.setPartialInvoices(counts[1]);
        report.setPendingInvoices(counts[2]);
        report.setVoidedInvoices(counts[3]);
        report.setGrossSales(roundMoney(totals[0]));
        report.setTotalDiscounts(roundMoney(totals[1]));
        report.setNetRevenue(roundMoney(totals[2]));
        report.setTotalCollected(roundMoney(totals[3]));
        report.setOutstandingBalance(roundMoney(totals[4]));
        report.setRevenueByCashier(byCashier);
        report.setRevenueByPaymentMethod(loadPaymentBreakdown(conn, start, end, status, method));
        report.setTopMedicines(loadTopMedicines(conn, start, end, status));
        return report;
    }

    private InventoryReport buildInventoryReport(Connection conn, String categoryFilter, String healthFilter,
                                                 int expiryWindowDays, String keyword) throws SQLException {
        String cat = normalizeFilter(categoryFilter), health = normalizeFilter(healthFilter);
        String search = ReportCheck.cleanText(keyword).toLowerCase();
        String desc = "Category=" + cat + ", Health=" + health + ", ExpiryWindow=" + expiryWindowDays + "d"
                + (search.isEmpty() ? "" : ", Keyword='" + search + "'");
        InventoryReport report = new InventoryReport("INV-" + nowStamp(),
                "Inventory & Stock Valuation Report", currentUsername(), desc, expiryWindowDays);

        String sql = "SELECT m.medicine_id, m.medicine_code, m.name, m.strength, m.category, m.manufacturer, "
                + "m.selling_price, m.reorder_level, m.active, "
                + "COALESCE(SUM(CASE WHEN b.active = 1 AND b.quantity > 0 AND b.expiry_date >= CURDATE() THEN b.quantity ELSE 0 END), 0) AS saleable_qty, "
                + "COALESCE(SUM(CASE WHEN b.active = 1 AND b.quantity > 0 AND b.expiry_date < CURDATE() THEN b.quantity ELSE 0 END), 0) AS expired_qty, "
                + "COALESCE(SUM(CASE WHEN b.active = 1 AND b.quantity > 0 AND b.expiry_date >= CURDATE() "
                + "    AND b.expiry_date <= DATE_ADD(CURDATE(), INTERVAL ? DAY) THEN b.quantity ELSE 0 END), 0) AS soon_qty, "
                + "MIN(CASE WHEN b.active = 1 AND b.quantity > 0 AND b.expiry_date >= CURDATE() THEN b.expiry_date ELSE NULL END) AS nearest_expiry "
                + "FROM medicines m LEFT JOIN medicine_batches b ON m.medicine_id = b.medicine_id "
                + "GROUP BY m.medicine_id, m.medicine_code, m.name, m.strength, m.category, m.manufacturer, "
                + "m.selling_price, m.reorder_level, m.active ORDER BY m.name ASC";

        ArrayList<InventoryReportRow> rows = new ArrayList<>();
        HashMap<String, Integer> unitsByCat = new HashMap<>();
        HashMap<String, Double> valueByCat = new HashMap<>();
        int[] stats = new int[7]; // active, saleable, expired, low, out, soonCount, expCount
        double[] retailSum = new double[1];

        runQuery(conn, sql, rs -> {
            while (rs.next()) {
                MedicineCategory category = MedicineCategory.fromText(rs.getString("category"));
                String code = rs.getString("medicine_code"), name = rs.getString("name");
                String strength = rs.getString("strength"), mfg = rs.getString("manufacturer");
                boolean active = rs.getBoolean("active");
                int reorder = rs.getInt("reorder_level"), saleable = rs.getInt("saleable_qty");
                int expired = rs.getInt("expired_qty"), soon = rs.getInt("soon_qty");
                Date nearest = rs.getDate("nearest_expiry");

                if (!"ALL".equals(cat) && !category.name().equalsIgnoreCase(cat)) continue;
                if (!search.isEmpty() && !(code + " " + name + " " + strength + " " + mfg).toLowerCase().contains(search)) continue;
                if (!matchesHealthFilter(health, active, saleable, reorder, soon, expired)) continue;

                InventoryReportRow row = new InventoryReportRow(rs.getInt("medicine_id"), code, name, strength, category,
                        mfg, rs.getDouble("selling_price"), reorder, saleable, expired,
                        nearest != null ? nearest.toLocalDate() : null, active,
                        resolveStockHealth(active, saleable, reorder, soon, expired));
                rows.add(row);

                if (active) stats[0]++;
                stats[1] += saleable;
                stats[2] += expired;
                double rowVal = row.getStockRetailValue();
                retailSum[0] += rowVal;
                if (active && saleable == 0) stats[4]++;
                else if (active && saleable <= reorder) stats[3]++;
                if (soon > 0) stats[5]++;
                if (expired > 0) stats[6]++;

                String catKey = category.name();
                unitsByCat.put(catKey, unitsByCat.getOrDefault(catKey, 0) + saleable);
                valueByCat.put(catKey, roundMoney(valueByCat.getOrDefault(catKey, 0.0) + rowVal));
            }
        }, expiryWindowDays);

        report.setRows(rows);
        report.setTotalMedicines(rows.size());
        report.setActiveMedicines(stats[0]);
        report.setTotalSaleableUnits(stats[1]);
        report.setTotalExpiredUnits(stats[2]);
        report.setTotalRetailValue(roundMoney(retailSum[0]));
        report.setLowStockCount(stats[3]);
        report.setOutOfStockCount(stats[4]);
        report.setExpiringSoonCount(stats[5]);
        report.setExpiredBatchCount(stats[6]);
        report.setUnitsByCategory(unitsByCat);
        report.setValueByCategory(valueByCat);
        return report;
    }

    private PurchaseReport buildPurchaseReport(Connection conn, LocalDate start, LocalDate end, String statusFilter,
                                               int supplierId, String keyword) throws SQLException {
        String status = normalizeFilter(statusFilter), search = ReportCheck.cleanText(keyword);
        String desc = "Status=" + status + (supplierId > 0 ? ", SupplierID=" + supplierId : ", Supplier=ALL")
                + (search.isEmpty() ? "" : ", Keyword='" + search + "'");
        PurchaseReport report = new PurchaseReport("PUR-" + nowStamp(), "Supplier & Purchase Report",
                start, end, currentUsername(), desc);

        StringBuilder sql = new StringBuilder(
                "SELECT po.po_id, po.po_number, po.order_date, po.expected_date, po.status, po.total_amount, "
                + "s.company_name, s.supplier_type, "
                + "COALESCE((SELECT SUM(pi.ordered_qty) FROM purchase_order_items pi WHERE pi.po_id = po.po_id), 0) AS ordered_units, "
                + "COALESCE((SELECT SUM(pi.received_qty) FROM purchase_order_items pi WHERE pi.po_id = po.po_id), 0) AS received_units "
                + "FROM purchase_orders po JOIN suppliers s ON po.supplier_id = s.supplier_id WHERE 1=1 ");
        ArrayList<Object> params = new ArrayList<>();
        appendDateRange(sql, params, "po.order_date", start, end);
        if (!"ALL".equals(status)) { sql.append("AND po.status = ? "); params.add(status); }
        if (supplierId > 0) { sql.append("AND po.supplier_id = ? "); params.add(supplierId); }
        appendKeywordFilter(sql, params, search, "po.po_number", "s.company_name", "s.supplier_code");
        sql.append("ORDER BY po.order_date DESC, po.po_id DESC");

        ArrayList<PurchaseReportRow> rows = new ArrayList<>();
        HashMap<String, Double> spendBySupplier = new HashMap<>();
        HashMap<String, Integer> statusCounts = new HashMap<>();
        LocalDate today = LocalDate.now();
        int[] overdue = new int[1];
        double[] orderedValue = new double[1];

        runQuery(conn, sql.toString(), rs -> {
            while (rs.next()) {
                Date od = rs.getDate("order_date"), ed = rs.getDate("expected_date");
                LocalDate expected = ed != null ? ed.toLocalDate() : null;
                String poStatus = rs.getString("status"), supplier = rs.getString("company_name");
                double amt = rs.getDouble("total_amount");
                boolean isOverdue = ("ORDERED".equalsIgnoreCase(poStatus) || "PARTIAL".equalsIgnoreCase(poStatus))
                        && expected != null && expected.isBefore(today);

                rows.add(new PurchaseReportRow(rs.getInt("po_id"), rs.getString("po_number"),
                        od != null ? od.toLocalDate() : null, expected, supplier, rs.getString("supplier_type"),
                        poStatus, rs.getInt("ordered_units"), rs.getInt("received_units"), amt, isOverdue));
                if (isOverdue) overdue[0]++;

                String key = poStatus.toUpperCase();
                statusCounts.put(key, statusCounts.getOrDefault(key, 0) + 1);
                if (!"CANCELLED".equals(key)) {
                    orderedValue[0] += amt;
                    spendBySupplier.put(supplier, roundMoney(spendBySupplier.getOrDefault(supplier, 0.0) + amt));
                }
            }
        }, params.toArray());

        report.setRows(rows);
        report.setTotalOrders(rows.size());
        report.setPendingOrders(statusCounts.getOrDefault("PENDING", 0));
        report.setOrderedCount(statusCounts.getOrDefault("ORDERED", 0));
        report.setPartialOrders(statusCounts.getOrDefault("PARTIAL", 0));
        report.setReceivedOrders(statusCounts.getOrDefault("RECEIVED", 0));
        report.setCancelledOrders(statusCounts.getOrDefault("CANCELLED", 0));
        report.setOverdueOrders(overdue[0]);
        report.setTotalOrderedValue(roundMoney(orderedValue[0]));
        report.setSpendBySupplier(spendBySupplier);
        report.setOrdersByStatus(statusCounts);
        loadReceiptTotals(conn, report, start, end, supplierId);
        return report;
    }

    // --- Dashboard Populators & Breakdown Helpers ---

    private void fillSalesStats(DashboardStats stats, SalesReport sales) {
        stats.setPeriodSalesRevenue(sales.getNetRevenue());
        stats.setPeriodCollectedAmount(sales.getTotalCollected());
        stats.setOutstandingReceivables(sales.getOutstandingBalance());
        stats.setPeriodInvoiceCount(sales.getTotalInvoices() - sales.getVoidedInvoices());

        int partial = 0;
        LinkedHashMap<String, Double> daily = new LinkedHashMap<>();
        ArrayList<SalesReportRow> rows = sales.getRows();
        for (int i = rows.size() - 1; i >= 0; i--) {
            SalesReportRow r = rows.get(i);
            if ("VOIDED".equalsIgnoreCase(r.getStatus())) continue;
            if (r.getBalance() > 0.009) {
                partial++;
                stats.getAttentionItems().add(new String[] { "Billing", r.getInvoiceNo(),
                        r.getCustomerName() + String.format(" has LKR %,.2f balance due (%s)", r.getBalance(), r.getStatus()), "WARNING" });
            }
            if (r.getCreatedAt() != null) {
                String dayKey = r.getCreatedAt().toLocalDate().toString().substring(5);
                daily.put(dayKey, roundMoney(daily.getOrDefault(dayKey, 0.0) + r.getNetTotal()));
            }
        }
        stats.setPartialInvoiceCount(partial);
        stats.setRevenueByDay(daily);
    }

    private void fillInventoryStats(DashboardStats stats, InventoryReport inv) {
        int units = 0, low = 0, out = 0, near = 0, expired = 0;
        double value = 0;
        LinkedHashMap<String, Double> byCat = new LinkedHashMap<>();
        LocalDate nearCutoff = LocalDate.now().plusDays(NEAR_EXPIRY_DAYS);

        for (InventoryReportRow r : inv.getRows()) {
            if (!r.isActive()) continue;
            String label = r.getMedicineCode() + " - " + r.getMedicineName() + " (" + r.getStrength() + ")";
            units += r.getSaleableStock();
            value += r.getStockRetailValue();
            String cat = r.getCategory().name();
            byCat.put(cat, roundMoney(byCat.getOrDefault(cat, 0.0) + r.getStockRetailValue()));

            if (r.getSaleableStock() == 0) {
                out++;
                stats.getAttentionItems().add(new String[] { "Inventory", label, "Out of saleable stock (Reorder: " + r.getReorderLevel() + ")", "CRITICAL" });
            } else if (r.getSaleableStock() <= r.getReorderLevel()) {
                low++;
                stats.getAttentionItems().add(new String[] { "Inventory", label, "Low stock: " + r.getSaleableStock() + " left (Reorder: " + r.getReorderLevel() + ")", "WARNING" });
            }
            if (r.getExpiredStock() > 0) {
                expired++;
                stats.getAttentionItems().add(new String[] { "Expiry", label, r.getExpiredStock() + " expired units still in active batches", "CRITICAL" });
            }
            if (r.getNearestExpiry() != null && !r.getNearestExpiry().isAfter(nearCutoff)) {
                near++;
                stats.getAttentionItems().add(new String[] { "Expiry", label, "Batch expiring on " + r.getNearestExpiry(), "HIGH" });
            }
        }
        stats.setActiveMedicinesCount(inv.getActiveMedicines());
        stats.setTotalSaleableUnits(units);
        stats.setStockRetailValue(roundMoney(value));
        stats.setLowStockCount(low);
        stats.setOutOfStockCount(out);
        stats.setNearExpiryBatchCount(near);
        stats.setExpiredBatchCount(expired);
        stats.setStockValueByCategory(byCat);
    }

    private void fillPurchaseStats(Connection conn, DashboardStats stats, PurchaseReport purchases,
                                   LocalDate start, LocalDate end) throws SQLException {
        stats.setActiveSuppliersCount(queryInt(conn, "SELECT COUNT(*) FROM suppliers WHERE active = 1"));
        stats.setOpenPurchaseOrders(purchases.getPendingOrders() + purchases.getOrderedCount() + purchases.getPartialOrders());
        stats.setOverduePurchaseOrders(purchases.getOverdueOrders());

        double spend = 0;
        for (PurchaseReportRow r : purchases.getRows()) {
            if (r.isOverdue()) {
                stats.getAttentionItems().add(new String[] { "Purchase", r.getPoNumber(),
                        r.getSupplierName() + " delivery overdue (Expected: " + r.getExpectedDate() + ")", "HIGH" });
            }
            boolean inRange = r.getOrderDate() != null && (start == null || !r.getOrderDate().isBefore(start))
                    && (end == null || !r.getOrderDate().isAfter(end));
            if (inRange && !"CANCELLED".equalsIgnoreCase(r.getStatus())) spend += r.getTotalAmount();
        }
        stats.setPeriodPurchaseSpend(roundMoney(spend));
    }

    private void loadPeopleAndRxStats(Connection conn, DashboardStats stats) throws SQLException {
        stats.setActiveCustomersCount(queryInt(conn, "SELECT COUNT(*) FROM customers WHERE active = 1"));
        stats.setPendingPrescriptionsCount(queryInt(conn, "SELECT COUNT(*) FROM prescriptions WHERE status = 'PENDING'"));
        stats.setDispensedPrescriptionsCount(queryInt(conn, "SELECT COUNT(*) FROM prescriptions WHERE status = 'DISPENSED'"));
        if (stats.getPendingPrescriptionsCount() > 0) {
            stats.getAttentionItems().add(new String[] { "Prescriptions", stats.getPendingPrescriptionsCount() + " Pending Rx",
                    "Prescriptions awaiting pharmacist verification", "WARNING" });
        }

        HashMap<String, Integer> roles = new HashMap<>();
        int[] staff = new int[1];
        runQuery(conn, "SELECT role, COUNT(*) AS cnt FROM users WHERE active = 1 GROUP BY role", rs -> {
            while (rs.next()) {
                int cnt = rs.getInt("cnt");
                roles.put(rs.getString("role"), cnt);
                staff[0] += cnt;
            }
        });
        stats.setStaffByRole(roles);
        stats.setActiveUsersCount(staff[0]);
    }

    private HashMap<String, Double> loadPaymentBreakdown(Connection conn, LocalDate start, LocalDate end,
                                                         String status, String method) throws SQLException {
        HashMap<String, Double> map = new HashMap<>();
        StringBuilder sql = new StringBuilder(
                "SELECT p.payment_method, COALESCE(SUM(p.amount_applied), 0) AS total_applied "
                + "FROM payments p JOIN invoices i ON p.invoice_id = i.invoice_id WHERE i.status <> 'VOIDED' ");
        ArrayList<Object> params = new ArrayList<>();
        appendDateRange(sql, params, "DATE(i.created_at)", start, end);
        if (!"ALL".equals(status)) { sql.append("AND i.status = ? "); params.add(status); }
        if (!"ALL".equals(method)) { sql.append("AND p.payment_method = ? "); params.add(method); }
        sql.append("GROUP BY p.payment_method ORDER BY total_applied DESC");

        runQuery(conn, sql.toString(), rs -> {
            while (rs.next()) map.put(rs.getString("payment_method"), roundMoney(rs.getDouble("total_applied")));
        }, params.toArray());
        return map;
    }

    private ArrayList<String[]> loadTopMedicines(Connection conn, LocalDate start, LocalDate end, String status)
            throws SQLException {
        ArrayList<String[]> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder(
                "SELECT ii.medicine_code, ii.medicine_name, SUM(ii.quantity) AS total_qty, SUM(ii.line_total) AS total_rev "
                + "FROM invoice_items ii JOIN invoices i ON ii.invoice_id = i.invoice_id WHERE i.status <> 'VOIDED' ");
        ArrayList<Object> params = new ArrayList<>();
        appendDateRange(sql, params, "DATE(i.created_at)", start, end);
        if (!"ALL".equals(status) && !"VOIDED".equals(status)) { sql.append("AND i.status = ? "); params.add(status); }
        sql.append("GROUP BY ii.medicine_code, ii.medicine_name ORDER BY total_rev DESC, total_qty DESC LIMIT 10");

        runQuery(conn, sql.toString(), rs -> {
            while (rs.next()) {
                list.add(new String[] { rs.getString("medicine_code"), rs.getString("medicine_name"),
                        String.valueOf(rs.getInt("total_qty")), String.format("%.2f", rs.getDouble("total_rev")) });
            }
        }, params.toArray());
        return list;
    }

    private void loadReceiptTotals(Connection conn, PurchaseReport report, LocalDate start, LocalDate end, int supplierId)
            throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT COUNT(*) AS grn_count, COALESCE(SUM(total_value), 0) AS total_val FROM stock_receipts WHERE 1=1 ");
        ArrayList<Object> params = new ArrayList<>();
        appendDateRange(sql, params, "received_date", start, end);
        if (supplierId > 0) { sql.append("AND supplier_id = ? "); params.add(supplierId); }

        runQuery(conn, sql.toString(), rs -> {
            if (rs.next()) {
                report.setTotalReceipts(rs.getInt("grn_count"));
                report.setTotalReceivedValue(roundMoney(rs.getDouble("total_val")));
            }
        }, params.toArray());
    }

    // --- Shared JDBC & Formatting Utilities ---

    private <T> T withConnection(ConnTask<T> task) throws SQLException {
        Connection conn = null;
        try {
            conn = Database.getConnection();
            return task.run(conn);
        } catch (SQLException e) {
            throw e;
        } catch (Exception e) {
            throw new SQLException(e.getMessage(), e);
        } finally {
            Database.close(conn, null, null);
        }
    }

    private void runQuery(Connection conn, String sql, ResultHandler handler, Object... params) throws SQLException {
        PreparedStatement stmt = null;
        ResultSet rs = null;
        try {
            stmt = prepare(conn, sql, params);
            rs = stmt.executeQuery();
            handler.handle(rs);
        } finally {
            Database.close(null, stmt, rs);
        }
    }

    private void runPresetUpdate(String sql, String logText, Object... params)
            throws InvalidInputException, SQLException {
        Connection conn = null;
        PreparedStatement stmt = null;
        try {
            conn = Database.getConnection();
            stmt = prepare(conn, sql, params);
            if (stmt.executeUpdate() == 0) throw new InvalidInputException("Selected report preset was not found.");
            ActivityLog.record(currentUsername(), logText);
        } finally {
            Database.close(conn, stmt, null);
        }
    }

    private int queryInt(Connection conn, String sql, Object... params) throws SQLException {
        int[] result = new int[1];
        runQuery(conn, sql, rs -> { if (rs.next()) result[0] = rs.getInt(1); }, params);
        return result[0];
    }

    private void bindPreset(PreparedStatement stmt, String code, String title, ReportType type,
                            LocalDate from, LocalDate to, String filter, String notes) throws SQLException {
        stmt.setString(1, code);
        stmt.setString(2, title);
        stmt.setString(3, type.name());
        if (from != null) stmt.setDate(4, Date.valueOf(from)); else stmt.setNull(4, Types.DATE);
        if (to != null) stmt.setDate(5, Date.valueOf(to)); else stmt.setNull(5, Types.DATE);
        stmt.setString(6, filter.isEmpty() ? null : filter);
        stmt.setString(7, notes.isEmpty() ? null : notes);
    }

    private String resolveStockHealth(boolean active, int saleable, int reorder, int soon, int expired) {
        if (!active) return "INACTIVE";
        if (saleable == 0) return "OUT OF STOCK";
        if (saleable <= reorder) return "LOW STOCK";
        if (soon > 0) return "EXPIRING SOON";
        if (expired > 0) return "HAS EXPIRED";
        return "HEALTHY";
    }

    private boolean matchesHealthFilter(String filter, boolean active, int saleable, int reorder, int soon, int expired) {
        switch (filter) {
            case "OUT_OF_STOCK": return active && saleable == 0;
            case "LOW_STOCK": return active && saleable <= reorder;
            case "EXPIRING_SOON": return soon > 0;
            case "EXPIRED": return expired > 0;
            case "HEALTHY": return active && saleable > reorder && soon == 0 && expired == 0;
            default: return true;
        }
    }

    private void appendDateRange(StringBuilder sql, ArrayList<Object> params, String col, LocalDate start, LocalDate end) {
        if (start != null) { sql.append("AND ").append(col).append(" >= ? "); params.add(Date.valueOf(start)); }
        if (end != null) { sql.append("AND ").append(col).append(" <= ? "); params.add(Date.valueOf(end)); }
    }

    private void appendKeywordFilter(StringBuilder sql, ArrayList<Object> params, String keyword, String... cols) {
        if (keyword.isEmpty() || cols.length == 0) return;
        String like = "%" + keyword.toLowerCase() + "%";
        sql.append("AND (");
        for (int i = 0; i < cols.length; i++) {
            if (i > 0) sql.append(" OR ");
            sql.append("LOWER(").append(cols[i]).append(") LIKE ?");
            params.add(like);
        }
        sql.append(") ");
    }

    private PreparedStatement prepare(Connection conn, String sql, Object... params) throws SQLException {
        PreparedStatement stmt = conn.prepareStatement(sql);
        for (int i = 0; i < params.length; i++) {
            Object val = params[i];
            if (val instanceof Date) stmt.setDate(i + 1, (Date) val);
            else if (val instanceof Timestamp) stmt.setTimestamp(i + 1, (Timestamp) val);
            else if (val instanceof Integer) stmt.setInt(i + 1, (Integer) val);
            else if (val instanceof Boolean) stmt.setBoolean(i + 1, (Boolean) val);
            else stmt.setString(i + 1, String.valueOf(val));
        }
        return stmt;
    }

    private String joinCsvRow(String[] cells) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(ReportCheck.escapeCsv(cells[i]));
        }
        return sb.toString();
    }

    private String normalizeFilter(String filter) {
        String clean = ReportCheck.cleanText(filter).toUpperCase();
        return clean.isEmpty() ? "ALL" : clean;
    }

    private double roundMoney(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private String nowStamp() {
        return LocalDateTime.now().format(FILE_TIME);
    }

    private String currentUsername() {
        User user = Session.getCurrentUser();
        return user != null ? user.getUsername() : "system";
    }
}
