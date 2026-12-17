package pharmacy.model;

import java.time.LocalDate;

// Represents a single medicine batch received under a Goods Received Note (StockReceipt).
public class StockReceiptItem {

    private int receiptItemId;
    private int receiptId;
    private int poItemId;
    private int medicineId;
    private String medicineName;
    private int batchId;
    private String batchNo;
    private LocalDate expiryDate;
    private int receivedQty;
    private double unitCost;
    private double lineTotal;

    // Constructor 1: used when submitting a new stock receipt line
    public StockReceiptItem(int poItemId, int medicineId, String medicineName,
                            String batchNo, LocalDate expiryDate, int receivedQty, double unitCost) {
        this(0, 0, poItemId, medicineId, medicineName, 0, batchNo, expiryDate,
                receivedQty, unitCost, Math.round(receivedQty * unitCost * 100.0) / 100.0);
    }

    // Constructor 2 (overloaded): used when loading a stock receipt item from MySQL
    public StockReceiptItem(int receiptItemId, int receiptId, int poItemId, int medicineId,
                            String medicineName, int batchId, String batchNo, LocalDate expiryDate,
                            int receivedQty, double unitCost, double lineTotal) {
        this.receiptItemId = receiptItemId;
        this.receiptId = receiptId;
        this.poItemId = poItemId;
        this.medicineId = medicineId;
        this.medicineName = medicineName;
        this.batchId = batchId;
        this.batchNo = batchNo;
        this.expiryDate = expiryDate;
        this.receivedQty = receivedQty;
        this.unitCost = unitCost;
        this.lineTotal = lineTotal;
    }

    public int getReceiptItemId() {
        return receiptItemId;
    }

    public void setReceiptItemId(int receiptItemId) {
        this.receiptItemId = receiptItemId;
    }

    public int getReceiptId() {
        return receiptId;
    }

    public void setReceiptId(int receiptId) {
        this.receiptId = receiptId;
    }

    public int getPoItemId() {
        return poItemId;
    }

    public void setPoItemId(int poItemId) {
        this.poItemId = poItemId;
    }

    public int getMedicineId() {
        return medicineId;
    }

    public void setMedicineId(int medicineId) {
        this.medicineId = medicineId;
    }

    public String getMedicineName() {
        return medicineName;
    }

    public void setMedicineName(String medicineName) {
        this.medicineName = medicineName;
    }

    public int getBatchId() {
        return batchId;
    }

    public void setBatchId(int batchId) {
        this.batchId = batchId;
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

    public int getReceivedQty() {
        return receivedQty;
    }

    public void setReceivedQty(int receivedQty) {
        this.receivedQty = receivedQty;
    }

    public double getUnitCost() {
        return unitCost;
    }

    public void setUnitCost(double unitCost) {
        this.unitCost = unitCost;
    }

    public double getLineTotal() {
        return lineTotal;
    }

    public void setLineTotal(double lineTotal) {
        this.lineTotal = lineTotal;
    }
}
