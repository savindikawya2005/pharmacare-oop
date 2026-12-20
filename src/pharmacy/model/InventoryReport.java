package pharmacy.model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

// Concrete report for Medicine & Batch Inventory valuation and stock health (Member 6).
public class InventoryReport extends PharmacyReport {

    private int totalMedicines;
    private int activeMedicines;
    private int totalSaleableUnits;
    private int totalExpiredUnits;
    private double totalRetailValue;
    private int lowStockCount;
    private int outOfStockCount;
    private int expiringSoonCount;
    private int expiredBatchCount;
    private int expiryWindowDays;

    private ArrayList<InventoryReportRow> rows = new ArrayList<>();
    private HashMap<String, Integer> unitsByCategory = new HashMap<>();
    private HashMap<String, Double> valueByCategory = new HashMap<>();

    public InventoryReport(String reportCode, String title, String generatedBy,
                           String filterDescription, int expiryWindowDays) {
        super(reportCode, title, generatedBy, filterDescription);
        this.expiryWindowDays = expiryWindowDays;
    }

    @Override
    public ReportType getReportType() {
        return ReportType.INVENTORY;
    }

    @Override
    public String getKeyMetricLabel() {
        return "Saleable Stock Retail Value";
    }

    @Override
    public String getKeyMetricValue() {
        return String.format("LKR %,.2f", totalRetailValue);
    }

    @Override
    public String[] getColumnHeaders() {
        return new String[] {
                "Code", "Medicine", "Strength", "Category", "Price (LKR)",
                "Reorder", "Saleable Qty", "Expired Qty", "Stock Value (LKR)",
                "Nearest Expiry", "Health Status"
        };
    }

    @Override
    public ArrayList<String[]> getTableRows() {
        ArrayList<String[]> table = new ArrayList<>();
        for (InventoryReportRow row : rows) {
            table.add(new String[] {
                    row.getMedicineCode(),
                    row.getMedicineName(),
                    row.getStrength(),
                    row.getCategory().name(),
                    String.format("%.2f", row.getSellingPrice()),
                    String.valueOf(row.getReorderLevel()),
                    String.valueOf(row.getSaleableStock()),
                    String.valueOf(row.getExpiredStock()),
                    String.format("%.2f", row.getStockRetailValue()),
                    row.getNearestExpiry() != null ? row.getNearestExpiry().toString() : "-",
                    row.getHealthStatus()
            });
        }
        return table;
    }

    @Override
    public String buildTextSummary() {
        StringBuilder sb = new StringBuilder(formatHeaderBlock());
        sb.append(String.format("Medicines Listed   : %d  (Active: %d)%n", totalMedicines, activeMedicines));
        sb.append(String.format("Saleable Units     : %d  |  Expired Units: %d%n", totalSaleableUnits, totalExpiredUnits));
        sb.append(String.format("Total Retail Value : LKR %,.2f%n", totalRetailValue));
        sb.append(String.format("Stock Warnings     : Out of Stock: %d | Low Stock: %d | Expiring (<=%dd): %d | Expired Batches: %d%n",
                outOfStockCount, lowStockCount, expiryWindowDays, expiringSoonCount, expiredBatchCount));

        sb.append("\nStock & Value by Category:\n");
        if (unitsByCategory.isEmpty()) {
            sb.append("  No inventory records matched.\n");
        } else {
            for (Map.Entry<String, Integer> entry : unitsByCategory.entrySet()) {
                double val = valueByCategory.getOrDefault(entry.getKey(), 0.0);
                sb.append(String.format("  - %-14s Units: %-6d Value: LKR %,.2f%n",
                        entry.getKey(), entry.getValue(), val));
            }
        }

        sb.append("\nMedicine Inventory Breakdown:\n");
        for (InventoryReportRow r : rows) {
            sb.append(String.format("  %-10s | %-22s | Saleable: %4d | Expired: %3d | Value: %10.2f | %s%n",
                    r.getMedicineCode(),
                    r.getMedicineName() + " " + r.getStrength(),
                    r.getSaleableStock(),
                    r.getExpiredStock(),
                    r.getStockRetailValue(),
                    r.getHealthStatus()));
        }
        return sb.toString();
    }

    public int getTotalMedicines() {
        return totalMedicines;
    }

    public void setTotalMedicines(int totalMedicines) {
        this.totalMedicines = totalMedicines;
    }

    public int getActiveMedicines() {
        return activeMedicines;
    }

    public void setActiveMedicines(int activeMedicines) {
        this.activeMedicines = activeMedicines;
    }

    public int getTotalSaleableUnits() {
        return totalSaleableUnits;
    }

    public void setTotalSaleableUnits(int totalSaleableUnits) {
        this.totalSaleableUnits = totalSaleableUnits;
    }

    public int getTotalExpiredUnits() {
        return totalExpiredUnits;
    }

    public void setTotalExpiredUnits(int totalExpiredUnits) {
        this.totalExpiredUnits = totalExpiredUnits;
    }

    public double getTotalRetailValue() {
        return totalRetailValue;
    }

    public void setTotalRetailValue(double totalRetailValue) {
        this.totalRetailValue = totalRetailValue;
    }

    public int getLowStockCount() {
        return lowStockCount;
    }

    public void setLowStockCount(int lowStockCount) {
        this.lowStockCount = lowStockCount;
    }

    public int getOutOfStockCount() {
        return outOfStockCount;
    }

    public void setOutOfStockCount(int outOfStockCount) {
        this.outOfStockCount = outOfStockCount;
    }

    public int getExpiringSoonCount() {
        return expiringSoonCount;
    }

    public void setExpiringSoonCount(int expiringSoonCount) {
        this.expiringSoonCount = expiringSoonCount;
    }

    public int getExpiredBatchCount() {
        return expiredBatchCount;
    }

    public void setExpiredBatchCount(int expiredBatchCount) {
        this.expiredBatchCount = expiredBatchCount;
    }

    public int getExpiryWindowDays() {
        return expiryWindowDays;
    }

    public void setExpiryWindowDays(int expiryWindowDays) {
        this.expiryWindowDays = expiryWindowDays;
    }

    public ArrayList<InventoryReportRow> getRows() {
        return rows;
    }

    public void setRows(ArrayList<InventoryReportRow> rows) {
        this.rows = rows != null ? rows : new ArrayList<>();
    }

    public HashMap<String, Integer> getUnitsByCategory() {
        return unitsByCategory;
    }

    public void setUnitsByCategory(HashMap<String, Integer> unitsByCategory) {
        this.unitsByCategory = unitsByCategory != null ? unitsByCategory : new HashMap<>();
    }

    public HashMap<String, Double> getValueByCategory() {
        return valueByCategory;
    }

    public void setValueByCategory(HashMap<String, Double> valueByCategory) {
        this.valueByCategory = valueByCategory != null ? valueByCategory : new HashMap<>();
    }
}
