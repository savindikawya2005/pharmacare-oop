package pharmacy.model;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

// Represents a single stock batch of a medicine with its own expiry date and quantity.
public class MedicineBatch {

    private int batchId;
    private int medicineId;
    private String medicineCode;
    private String medicineName;
    private String batchNo;
    private LocalDate expiryDate;
    private int quantity;
    private LocalDate receivedDate;
    private boolean active;

    // Constructor for creating a new batch before saving to MySQL
    public MedicineBatch(int medicineId, String batchNo, LocalDate expiryDate, int quantity, LocalDate receivedDate) {
        this(0, medicineId, "", "", batchNo, expiryDate, quantity, receivedDate, true);
    }

    // Overloaded constructor for loading a batch row from MySQL
    public MedicineBatch(int batchId, int medicineId, String medicineCode, String medicineName,
                         String batchNo, LocalDate expiryDate, int quantity,
                         LocalDate receivedDate, boolean active) {
        this.batchId = batchId;
        this.medicineId = medicineId;
        this.medicineCode = medicineCode;
        this.medicineName = medicineName;
        this.batchNo = batchNo;
        this.expiryDate = expiryDate;
        this.quantity = quantity;
        this.receivedDate = receivedDate;
        this.active = active;
    }

    public boolean isExpired() {
        return expiryDate != null && expiryDate.isBefore(LocalDate.now());
    }

    public long daysUntilExpiry() {
        if (expiryDate == null) {
            return Long.MAX_VALUE;
        }
        return ChronoUnit.DAYS.between(LocalDate.now(), expiryDate);
    }

    public boolean isExpiringSoon(int warningDays) {
        if (expiryDate == null || isExpired()) {
            return false;
        }
        long daysLeft = daysUntilExpiry();
        return daysLeft >= 0 && daysLeft <= warningDays;
    }

    public boolean isSaleable() {
        return active && quantity > 0 && !isExpired();
    }

    public String getStatusText(int warningDays) {
        if (!active) {
            return "Inactive";
        }
        if (isExpired()) {
            return "Expired";
        }
        if (isExpiringSoon(warningDays)) {
            return "Expiring Soon (" + daysUntilExpiry() + "d)";
        }
        if (quantity == 0) {
            return "Empty";
        }
        return "Valid";
    }

    public int getBatchId() {
        return batchId;
    }

    public void setBatchId(int batchId) {
        this.batchId = batchId;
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

    public String getMedicineName() {
        return medicineName;
    }

    public void setMedicineName(String medicineName) {
        this.medicineName = medicineName;
    }

    public String getBatchNo() {
        return batchNo;
    }

    public void setBatchNo(String batchNo) {
        this.batchNo = batchNo;
    }

    public LocalDate getExpiryDate() {
        return expiryDate;
    }

    public void setExpiryDate(LocalDate expiryDate) {
        this.expiryDate = expiryDate;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public LocalDate getReceivedDate() {
        return receivedDate;
    }

    public void setReceivedDate(LocalDate receivedDate) {
        this.receivedDate = receivedDate;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    @Override
    public String toString() {
        return batchNo + " (Exp: " + expiryDate + ", Qty: " + quantity + ")";
    }
}
