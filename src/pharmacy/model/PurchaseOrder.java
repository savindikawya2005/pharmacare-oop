package pharmacy.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;

// Represents a supplier purchase order and its ordered medicine items.
public class PurchaseOrder extends PurchaseDocument {

    private LocalDate expectedDate;
    private String status; // PENDING, ORDERED, PARTIAL, RECEIVED, CANCELLED
    private double totalAmount;
    private String approvedBy;
    private LocalDateTime approvedAt;
    private final ArrayList<PurchaseOrderItem> items;

    // Constructor 1: used when creating a new purchase order
    public PurchaseOrder(String poNumber, int supplierId, LocalDate orderDate,
                         LocalDate expectedDate, String notes, String createdBy) {
        this(0, poNumber, supplierId, "", orderDate, expectedDate, "PENDING",
                0.0, notes, null, null, createdBy, LocalDateTime.now());
    }

    // Constructor 2 (overloaded): used when loading a purchase order from MySQL
    public PurchaseOrder(int poId, String poNumber, int supplierId, String supplierName,
                         LocalDate orderDate, LocalDate expectedDate, String status,
                         double totalAmount, String notes, String approvedBy,
                         LocalDateTime approvedAt, String createdBy, LocalDateTime createdAt) {
        super(poId, poNumber, supplierId, supplierName, orderDate, notes, createdBy, createdAt);
        this.expectedDate = expectedDate;
        this.status = status;
        this.totalAmount = totalAmount;
        this.approvedBy = approvedBy;
        this.approvedAt = approvedAt;
        this.items = new ArrayList<>();
    }

    @Override
    public String getDocumentType() {
        return "PURCHASE_ORDER";
    }

    @Override
    public String getStatusLabel() {
        return status;
    }

    @Override
    public int getTotalUnits() {
        int total = 0;
        for (PurchaseOrderItem item : items) {
            total += item.getOrderedQty();
        }
        return total;
    }

    @Override
    public String getDocumentSummary() {
        return String.format("%s | Supplier: %s | Items: %d | Total: LKR %.2f | Status: %s",
                getDocumentNo(), getSupplierName(), items.size(), totalAmount, status);
    }

    public int getTotalReceivedUnits() {
        int total = 0;
        for (PurchaseOrderItem item : items) {
            total += item.getReceivedQty();
        }
        return total;
    }

    public int getTotalRemainingUnits() {
        return Math.max(0, getTotalUnits() - getTotalReceivedUnits());
    }

    public void recalculateTotal() {
        double sum = 0.0;
        for (PurchaseOrderItem item : items) {
            sum += item.getLineTotal();
        }
        this.totalAmount = Math.round(sum * 100.0) / 100.0;
    }

    public boolean isOverdue() {
        if (expectedDate == null) {
            return false;
        }
        if ("RECEIVED".equalsIgnoreCase(status) || "CANCELLED".equalsIgnoreCase(status)) {
            return false;
        }
        return expectedDate.isBefore(LocalDate.now());
    }

    public boolean canApprove() {
        return "PENDING".equalsIgnoreCase(status);
    }

    public boolean canReceiveStock() {
        return ("ORDERED".equalsIgnoreCase(status) || "PARTIAL".equalsIgnoreCase(status))
                && getTotalRemainingUnits() > 0;
    }

    public boolean canCancel() {
        return "PENDING".equalsIgnoreCase(status) || "ORDERED".equalsIgnoreCase(status);
    }

    public boolean canDelete() {
        return ("PENDING".equalsIgnoreCase(status) || "CANCELLED".equalsIgnoreCase(status))
                && getTotalReceivedUnits() == 0;
    }

    public void addItem(PurchaseOrderItem item) {
        if (item != null) {
            items.add(item);
            recalculateTotal();
        }
    }

    public ArrayList<PurchaseOrderItem> getItems() {
        return new ArrayList<>(items);
    }

    public void setItems(ArrayList<PurchaseOrderItem> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
    }

    public LocalDate getExpectedDate() {
        return expectedDate;
    }

    public void setExpectedDate(LocalDate expectedDate) {
        this.expectedDate = expectedDate;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public double getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(double totalAmount) {
        this.totalAmount = totalAmount;
    }

    public String getApprovedBy() {
        return approvedBy;
    }

    public void setApprovedBy(String approvedBy) {
        this.approvedBy = approvedBy;
    }

    public LocalDateTime getApprovedAt() {
        return approvedAt;
    }

    public void setApprovedAt(LocalDateTime approvedAt) {
        this.approvedAt = approvedAt;
    }

    @Override
    public String toString() {
        return getDocumentNo() + " - " + getSupplierName() + " [" + status + "]";
    }
}
