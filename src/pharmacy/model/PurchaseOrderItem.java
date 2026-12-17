package pharmacy.model;

// Represents a single medicine line item inside a purchase order.
public class PurchaseOrderItem {

    private int poItemId;
    private int poId;
    private int medicineId;
    private String medicineCode;
    private String medicineName;
    private int orderedQty;
    private int receivedQty;
    private double unitCost;
    private double lineTotal;

    // Constructor 1: used when building a new purchase order item in the UI
    public PurchaseOrderItem(int medicineId, String medicineCode, String medicineName,
                             int orderedQty, double unitCost) {
        this(0, 0, medicineId, medicineCode, medicineName, orderedQty, 0,
                unitCost, Math.round(orderedQty * unitCost * 100.0) / 100.0);
    }

    // Constructor 2 (overloaded): used when loading an item from MySQL
    public PurchaseOrderItem(int poItemId, int poId, int medicineId, String medicineCode,
                             String medicineName, int orderedQty, int receivedQty,
                             double unitCost, double lineTotal) {
        this.poItemId = poItemId;
        this.poId = poId;
        this.medicineId = medicineId;
        this.medicineCode = medicineCode;
        this.medicineName = medicineName;
        this.orderedQty = orderedQty;
        this.receivedQty = receivedQty;
        this.unitCost = unitCost;
        this.lineTotal = lineTotal;
    }

    public int getRemainingQty() {
        return Math.max(0, orderedQty - receivedQty);
    }

    public boolean isFullyReceived() {
        return receivedQty >= orderedQty;
    }

    public int getPoItemId() {
        return poItemId;
    }

    public void setPoItemId(int poItemId) {
        this.poItemId = poItemId;
    }

    public int getPoId() {
        return poId;
    }

    public void setPoId(int poId) {
        this.poId = poId;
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

    public int getOrderedQty() {
        return orderedQty;
    }

    public void setOrderedQty(int orderedQty) {
        this.orderedQty = orderedQty;
        this.lineTotal = Math.round(orderedQty * unitCost * 100.0) / 100.0;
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
        this.lineTotal = Math.round(orderedQty * unitCost * 100.0) / 100.0;
    }

    public double getLineTotal() {
        return lineTotal;
    }

    public void setLineTotal(double lineTotal) {
        this.lineTotal = lineTotal;
    }

    @Override
    public String toString() {
        return medicineCode + " - " + medicineName + " (Ordered: " + orderedQty
                + ", Remaining: " + getRemainingQty() + ")";
    }
}
