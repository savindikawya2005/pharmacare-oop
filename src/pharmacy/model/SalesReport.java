package pharmacy.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

// Concrete report for Sales & Billing analytics (Member 6).
public class SalesReport extends PharmacyReport {

    private int totalInvoices;
    private int paidInvoices;
    private int partialInvoices;
    private int pendingInvoices;
    private int voidedInvoices;
    private double grossSales;
    private double totalDiscounts;
    private double netRevenue;
    private double totalCollected;
    private double outstandingBalance;

    private ArrayList<SalesReportRow> rows = new ArrayList<>();
    private ArrayList<String[]> topMedicines = new ArrayList<>();
    private HashMap<String, Double> revenueByPaymentMethod = new HashMap<>();
    private HashMap<String, Double> revenueByCashier = new HashMap<>();

    public SalesReport(String reportCode, String title, LocalDate startDate, LocalDate endDate,
                       String generatedBy, String filterDescription) {
        super(reportCode, title, startDate, endDate, generatedBy, LocalDateTime.now(), filterDescription);
    }

    @Override
    public ReportType getReportType() {
        return ReportType.SALES;
    }

    @Override
    public String getKeyMetricLabel() {
        return "Net Revenue (excl. Voided)";
    }

    @Override
    public String getKeyMetricValue() {
        return String.format("LKR %,.2f", netRevenue);
    }

    @Override
    public String[] getColumnHeaders() {
        return new String[] {
                "Invoice No", "Date", "Customer", "Cashier", "Rx Ref",
                "Subtotal", "Discount", "Net Total", "Paid", "Balance", "Method", "Status"
        };
    }

    @Override
    public ArrayList<String[]> getTableRows() {
        ArrayList<String[]> table = new ArrayList<>();
        for (SalesReportRow row : rows) {
            table.add(new String[] {
                    row.getInvoiceNo(),
                    row.getCreatedAt() != null ? row.getCreatedAt().format(DISPLAY_TIME) : "-",
                    row.getCustomerName(),
                    row.getCashierUsername(),
                    row.getPrescriptionRef() != null && !row.getPrescriptionRef().isEmpty() ? row.getPrescriptionRef() : "-",
                    String.format("%.2f", row.getSubtotal()),
                    String.format("%.2f", row.getDiscountAmount()),
                    String.format("%.2f", row.getNetTotal()),
                    String.format("%.2f", row.getPaidAmount()),
                    String.format("%.2f", row.getBalance()),
                    row.getPaymentMethods() != null && !row.getPaymentMethods().isEmpty() ? row.getPaymentMethods() : "-",
                    row.getStatus()
            });
        }
        return table;
    }

    @Override
    public String buildTextSummary() {
        StringBuilder sb = new StringBuilder(formatHeaderBlock());
        sb.append(String.format("Total Invoices     : %d  (Paid: %d | Partial: %d | Pending: %d | Voided: %d)%n",
                totalInvoices, paidInvoices, partialInvoices, pendingInvoices, voidedInvoices));
        sb.append(String.format("Gross Sales        : LKR %,.2f%n", grossSales));
        sb.append(String.format("Total Discounts    : LKR %,.2f%n", totalDiscounts));
        sb.append(String.format("Net Revenue        : LKR %,.2f%n", netRevenue));
        sb.append(String.format("Collected Amount   : LKR %,.2f%n", totalCollected));
        sb.append(String.format("Outstanding Balance: LKR %,.2f%n", outstandingBalance));
        sb.append("\nPayment Method Breakdown:\n");
        if (revenueByPaymentMethod.isEmpty()) {
            sb.append("  No payments recorded in this filter.\n");
        } else {
            for (Map.Entry<String, Double> entry : revenueByPaymentMethod.entrySet()) {
                sb.append(String.format("  - %-16s LKR %,.2f%n", entry.getKey(), entry.getValue()));
            }
        }
        sb.append("\nTop Selling Medicines:\n");
        if (topMedicines.isEmpty()) {
            sb.append("  No medicine line items found.\n");
        } else {
            for (String[] med : topMedicines) {
                sb.append(String.format("  - %-10s %-28s Qty: %-6s Revenue: LKR %s%n",
                        med[0], med[1], med[2], med[3]));
            }
        }
        sb.append("\nInvoice Details:\n");
        for (SalesReportRow r : rows) {
            sb.append(String.format("  %-15s | %-16s | %-20s | Net: %10.2f | Paid: %10.2f | %s%n",
                    r.getInvoiceNo(),
                    r.getCreatedAt() != null ? r.getCreatedAt().format(DISPLAY_TIME) : "-",
                    r.getCustomerName(),
                    r.getNetTotal(),
                    r.getPaidAmount(),
                    r.getStatus()));
        }
        return sb.toString();
    }

    public int getTotalInvoices() {
        return totalInvoices;
    }

    public void setTotalInvoices(int totalInvoices) {
        this.totalInvoices = totalInvoices;
    }

    public int getPaidInvoices() {
        return paidInvoices;
    }

    public void setPaidInvoices(int paidInvoices) {
        this.paidInvoices = paidInvoices;
    }

    public int getPartialInvoices() {
        return partialInvoices;
    }

    public void setPartialInvoices(int partialInvoices) {
        this.partialInvoices = partialInvoices;
    }

    public int getPendingInvoices() {
        return pendingInvoices;
    }

    public void setPendingInvoices(int pendingInvoices) {
        this.pendingInvoices = pendingInvoices;
    }

    public int getVoidedInvoices() {
        return voidedInvoices;
    }

    public void setVoidedInvoices(int voidedInvoices) {
        this.voidedInvoices = voidedInvoices;
    }

    public double getGrossSales() {
        return grossSales;
    }

    public void setGrossSales(double grossSales) {
        this.grossSales = grossSales;
    }

    public double getTotalDiscounts() {
        return totalDiscounts;
    }

    public void setTotalDiscounts(double totalDiscounts) {
        this.totalDiscounts = totalDiscounts;
    }

    public double getNetRevenue() {
        return netRevenue;
    }

    public void setNetRevenue(double netRevenue) {
        this.netRevenue = netRevenue;
    }

    public double getTotalCollected() {
        return totalCollected;
    }

    public void setTotalCollected(double totalCollected) {
        this.totalCollected = totalCollected;
    }

    public double getOutstandingBalance() {
        return outstandingBalance;
    }

    public void setOutstandingBalance(double outstandingBalance) {
        this.outstandingBalance = outstandingBalance;
    }

    public ArrayList<SalesReportRow> getRows() {
        return rows;
    }

    public void setRows(ArrayList<SalesReportRow> rows) {
        this.rows = rows != null ? rows : new ArrayList<>();
    }

    public ArrayList<String[]> getTopMedicines() {
        return topMedicines;
    }

    public void setTopMedicines(ArrayList<String[]> topMedicines) {
        this.topMedicines = topMedicines != null ? topMedicines : new ArrayList<>();
    }

    public HashMap<String, Double> getRevenueByPaymentMethod() {
        return revenueByPaymentMethod;
    }

    public void setRevenueByPaymentMethod(HashMap<String, Double> revenueByPaymentMethod) {
        this.revenueByPaymentMethod = revenueByPaymentMethod != null ? revenueByPaymentMethod : new HashMap<>();
    }

    public HashMap<String, Double> getRevenueByCashier() {
        return revenueByCashier;
    }

    public void setRevenueByCashier(HashMap<String, Double> revenueByCashier) {
        this.revenueByCashier = revenueByCashier != null ? revenueByCashier : new HashMap<>();
    }
}
