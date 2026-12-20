package pharmacy.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

// Concrete report for Supplier & Purchase Order spend and fulfillment analytics (Member 6).
public class PurchaseReport extends PharmacyReport {

    private int totalOrders;
    private int pendingOrders;
    private int orderedCount;
    private int partialOrders;
    private int receivedOrders;
    private int cancelledOrders;
    private int overdueOrders;
    private int totalReceipts;
    private double totalOrderedValue;
    private double totalReceivedValue;

    private ArrayList<PurchaseReportRow> rows = new ArrayList<>();
    private HashMap<String, Double> spendBySupplier = new HashMap<>();
    private HashMap<String, Integer> ordersByStatus = new HashMap<>();

    public PurchaseReport(String reportCode, String title, LocalDate startDate, LocalDate endDate,
                          String generatedBy, String filterDescription) {
        super(reportCode, title, startDate, endDate, generatedBy, LocalDateTime.now(), filterDescription);
    }

    @Override
    public ReportType getReportType() {
        return ReportType.PURCHASE;
    }

    @Override
    public String getKeyMetricLabel() {
        return "Total Purchase Value (excl. Cancelled)";
    }

    @Override
    public String getKeyMetricValue() {
        return String.format("LKR %,.2f", totalOrderedValue);
    }

    @Override
    public String[] getColumnHeaders() {
        return new String[] {
                "PO Number", "Order Date", "Expected Date", "Supplier", "Type",
                "Status", "Ordered Qty", "Received Qty", "Order Value (LKR)", "Delivery Alert"
        };
    }

    @Override
    public ArrayList<String[]> getTableRows() {
        ArrayList<String[]> table = new ArrayList<>();
        for (PurchaseReportRow row : rows) {
            table.add(new String[] {
                    row.getPoNumber(),
                    row.getOrderDate() != null ? row.getOrderDate().toString() : "-",
                    row.getExpectedDate() != null ? row.getExpectedDate().toString() : "-",
                    row.getSupplierName(),
                    row.getSupplierType(),
                    row.getStatus(),
                    String.valueOf(row.getOrderedUnits()),
                    String.valueOf(row.getReceivedUnits()),
                    String.format("%.2f", row.getTotalAmount()),
                    row.isOverdue() ? "OVERDUE" : "ON TRACK"
            });
        }
        return table;
    }

    @Override
    public String buildTextSummary() {
        StringBuilder sb = new StringBuilder(formatHeaderBlock());
        sb.append(String.format("Total Purchase Orders : %d  (Overdue: %d | Receipts/GRNs: %d)%n",
                totalOrders, overdueOrders, totalReceipts));
        sb.append(String.format("Status Breakdown      : Pending: %d | Ordered: %d | Partial: %d | Received: %d | Cancelled: %d%n",
                pendingOrders, orderedCount, partialOrders, receivedOrders, cancelledOrders));
        sb.append(String.format("Ordered Value         : LKR %,.2f%n", totalOrderedValue));
        sb.append(String.format("Received (GRN) Value  : LKR %,.2f%n", totalReceivedValue));

        sb.append("\nSpend by Supplier:\n");
        if (spendBySupplier.isEmpty()) {
            sb.append("  No supplier spend recorded in this filter.\n");
        } else {
            for (Map.Entry<String, Double> entry : spendBySupplier.entrySet()) {
                sb.append(String.format("  - %-30s LKR %,.2f%n", entry.getKey(), entry.getValue()));
            }
        }

        sb.append("\nPurchase Order Details:\n");
        for (PurchaseReportRow r : rows) {
            sb.append(String.format("  %-13s | %-10s | %-26s | %-9s | Qty %d/%d | LKR %10.2f%s%n",
                    r.getPoNumber(),
                    r.getOrderDate() != null ? r.getOrderDate().toString() : "-",
                    r.getSupplierName(),
                    r.getStatus(),
                    r.getReceivedUnits(),
                    r.getOrderedUnits(),
                    r.getTotalAmount(),
                    r.isOverdue() ? " [OVERDUE]" : ""));
        }
        return sb.toString();
    }

    public int getTotalOrders() {
        return totalOrders;
    }

    public void setTotalOrders(int totalOrders) {
        this.totalOrders = totalOrders;
    }

    public int getPendingOrders() {
        return pendingOrders;
    }

    public void setPendingOrders(int pendingOrders) {
        this.pendingOrders = pendingOrders;
    }

    public int getOrderedCount() {
        return orderedCount;
    }

    public void setOrderedCount(int orderedCount) {
        this.orderedCount = orderedCount;
    }

    public int getPartialOrders() {
        return partialOrders;
    }

    public void setPartialOrders(int partialOrders) {
        this.partialOrders = partialOrders;
    }

    public int getReceivedOrders() {
        return receivedOrders;
    }

    public void setReceivedOrders(int receivedOrders) {
        this.receivedOrders = receivedOrders;
    }

    public int getCancelledOrders() {
        return cancelledOrders;
    }

    public void setCancelledOrders(int cancelledOrders) {
        this.cancelledOrders = cancelledOrders;
    }

    public int getOverdueOrders() {
        return overdueOrders;
    }

    public void setOverdueOrders(int overdueOrders) {
        this.overdueOrders = overdueOrders;
    }

    public int getTotalReceipts() {
        return totalReceipts;
    }

    public void setTotalReceipts(int totalReceipts) {
        this.totalReceipts = totalReceipts;
    }

    public double getTotalOrderedValue() {
        return totalOrderedValue;
    }

    public void setTotalOrderedValue(double totalOrderedValue) {
        this.totalOrderedValue = totalOrderedValue;
    }

    public double getTotalReceivedValue() {
        return totalReceivedValue;
    }

    public void setTotalReceivedValue(double totalReceivedValue) {
        this.totalReceivedValue = totalReceivedValue;
    }

    public ArrayList<PurchaseReportRow> getRows() {
        return rows;
    }

    public void setRows(ArrayList<PurchaseReportRow> rows) {
        this.rows = rows != null ? rows : new ArrayList<>();
    }

    public HashMap<String, Double> getSpendBySupplier() {
        return spendBySupplier;
    }

    public void setSpendBySupplier(HashMap<String, Double> spendBySupplier) {
        this.spendBySupplier = spendBySupplier != null ? spendBySupplier : new HashMap<>();
    }

    public HashMap<String, Integer> getOrdersByStatus() {
        return ordersByStatus;
    }

    public void setOrdersByStatus(HashMap<String, Integer> ordersByStatus) {
        this.ordersByStatus = ordersByStatus != null ? ordersByStatus : new HashMap<>();
    }
}
