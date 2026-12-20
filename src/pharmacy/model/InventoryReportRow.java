package pharmacy.model;

import java.time.LocalDate;

// Represents a single medicine row inside an InventoryReport.
public class InventoryReportRow {

    private final int medicineId;
    private final String medicineCode;
    private final String medicineName;
    private final String strength;
    private final MedicineCategory category;
    private final String manufacturer;
    private final double sellingPrice;
    private final int reorderLevel;
    private final int saleableStock;
    private final int expiredStock;
    private final LocalDate nearestExpiry;
    private final boolean active;
    private final String healthStatus;

    public InventoryReportRow(int medicineId, String medicineCode, String medicineName, String strength,
                              MedicineCategory category, String manufacturer, double sellingPrice,
                              int reorderLevel, int saleableStock, int expiredStock,
                              LocalDate nearestExpiry, boolean active, String healthStatus) {
        this.medicineId = medicineId;
        this.medicineCode = medicineCode;
        this.medicineName = medicineName;
        this.strength = strength;
        this.category = category;
        this.manufacturer = manufacturer;
        this.sellingPrice = sellingPrice;
        this.reorderLevel = reorderLevel;
        this.saleableStock = saleableStock;
        this.expiredStock = expiredStock;
        this.nearestExpiry = nearestExpiry;
        this.active = active;
        this.healthStatus = healthStatus;
    }

    public int getMedicineId() {
        return medicineId;
    }

    public String getMedicineCode() {
        return medicineCode;
    }

    public String getMedicineName() {
        return medicineName;
    }

    public String getStrength() {
        return strength;
    }

    public MedicineCategory getCategory() {
        return category;
    }

    public String getManufacturer() {
        return manufacturer;
    }

    public double getSellingPrice() {
        return sellingPrice;
    }

    public int getReorderLevel() {
        return reorderLevel;
    }

    public int getSaleableStock() {
        return saleableStock;
    }

    public int getExpiredStock() {
        return expiredStock;
    }

    public double getStockRetailValue() {
        return Math.round(sellingPrice * saleableStock * 100.0) / 100.0;
    }

    public LocalDate getNearestExpiry() {
        return nearestExpiry;
    }

    public boolean isActive() {
        return active;
    }

    public String getHealthStatus() {
        return healthStatus;
    }
}
