package pharmacy.model;

import java.time.LocalDateTime;
import java.util.ArrayList;

// Domain model for a medicine record and its related stock batches.
public class Medicine {

    private int medicineId;
    private String medicineCode;
    private String name;
    private String strength;
    private MedicineCategory category;
    private String manufacturer;
    private double sellingPrice;
    private int reorderLevel;
    private boolean prescriptionRequired;
    private boolean active;
    private LocalDateTime createdAt;
    private final ArrayList<MedicineBatch> batches;

    // Constructor for a new medicine before inserting into the database
    public Medicine(String medicineCode, String name, String strength, MedicineCategory category,
                    String manufacturer, double sellingPrice, int reorderLevel, boolean prescriptionRequired) {
        this(0, medicineCode, name, strength, category, manufacturer, sellingPrice,
                reorderLevel, prescriptionRequired, true, LocalDateTime.now());
    }

    // Overloaded constructor for loading an existing medicine from the database
    public Medicine(int medicineId, String medicineCode, String name, String strength, MedicineCategory category,
                    String manufacturer, double sellingPrice, int reorderLevel,
                    boolean prescriptionRequired, boolean active, LocalDateTime createdAt) {
        this.medicineId = medicineId;
        this.medicineCode = medicineCode;
        this.name = name;
        this.strength = strength;
        this.category = category;
        this.manufacturer = manufacturer;
        this.sellingPrice = sellingPrice;
        this.reorderLevel = reorderLevel;
        this.prescriptionRequired = prescriptionRequired;
        this.active = active;
        this.createdAt = createdAt;
        this.batches = new ArrayList<>();
    }

    // Computes total quantity from active, non-expired batches only
    public int getSaleableStock() {
        int total = 0;
        for (MedicineBatch batch : batches) {
            if (batch.isSaleable()) {
                total += batch.getQuantity();
            }
        }
        return total;
    }

    // Computes total quantity currently sitting in expired active batches
    public int getExpiredStock() {
        int total = 0;
        for (MedicineBatch batch : batches) {
            if (batch.isActive() && batch.isExpired() && batch.getQuantity() > 0) {
                total += batch.getQuantity();
            }
        }
        return total;
    }

    public boolean isLowStock() {
        return active && getSaleableStock() <= reorderLevel;
    }

    public void setBatches(ArrayList<MedicineBatch> list) {
        batches.clear();
        if (list != null) {
            batches.addAll(list);
        }
    }

    public void addBatch(MedicineBatch batch) {
        if (batch != null) {
            batches.add(batch);
        }
    }

    public ArrayList<MedicineBatch> getBatches() {
        return new ArrayList<>(batches);
    }

    public int getMedicineId() {
        return medicineId;
    }

    public void setMedicineId(int medicineId) {
        this.medicineId = medicineId;
    }

    public String getMedicineCode() {
        return medicineCode;
    }

    public void setMedicineCode(String medicineCode) {
        this.medicineCode = medicineCode;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getStrength() {
        return strength;
    }

    public void setStrength(String strength) {
        this.strength = strength;
    }

    public MedicineCategory getCategory() {
        return category;
    }

    public void setCategory(MedicineCategory category) {
        this.category = category;
    }

    public String getManufacturer() {
        return manufacturer;
    }

    public void setManufacturer(String manufacturer) {
        this.manufacturer = manufacturer;
    }

    public double getSellingPrice() {
        return sellingPrice;
    }

    public void setSellingPrice(double sellingPrice) {
        this.sellingPrice = sellingPrice;
    }

    public int getReorderLevel() {
        return reorderLevel;
    }

    public void setReorderLevel(int reorderLevel) {
        this.reorderLevel = reorderLevel;
    }

    public boolean isPrescriptionRequired() {
        return prescriptionRequired;
    }

    public void setPrescriptionRequired(boolean prescriptionRequired) {
        this.prescriptionRequired = prescriptionRequired;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    @Override
    public String toString() {
        return medicineCode + " - " + name + " (" + strength + ")";
    }
}
