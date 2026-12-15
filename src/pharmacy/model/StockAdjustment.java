package pharmacy.model;

import java.time.LocalDateTime;

// Stores a controlled stock correction made by an authorized staff member.
public class StockAdjustment {

    private int adjustmentId;
    private int batchId;
    private int medicineId;
    private String medicineName;
    private String batchNo;
    private int quantityChange;
    private String reason;
    private String adjustedBy;
    private LocalDateTime adjustedAt;

    public StockAdjustment(int adjustmentId, int batchId, int medicineId, String medicineName,
                           String batchNo, int quantityChange, String reason,
                           String adjustedBy, LocalDateTime adjustedAt) {
        this.adjustmentId = adjustmentId;
        this.batchId = batchId;
        this.medicineId = medicineId;
        this.medicineName = medicineName;
        this.batchNo = batchNo;
        this.quantityChange = quantityChange;
        this.reason = reason;
        this.adjustedBy = adjustedBy;
        this.adjustedAt = adjustedAt;
    }

    public int getAdjustmentId() {
        return adjustmentId;
    }

    public int getBatchId() {
        return batchId;
    }

    public int getMedicineId() {
        return medicineId;
    }

    public String getMedicineName() {
        return medicineName;
    }

    public String getBatchNo() {
        return batchNo;
    }

    public int getQuantityChange() {
        return quantityChange;
    }

    public String getReason() {
        return reason;
    }

    public String getAdjustedBy() {
        return adjustedBy;
    }

    public LocalDateTime getAdjustedAt() {
        return adjustedAt;
    }
}
