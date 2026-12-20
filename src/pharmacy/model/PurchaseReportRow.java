package pharmacy.model;

import java.time.LocalDate;

// Represents a single purchase order row inside a PurchaseReport.
public class PurchaseReportRow {

    private final int poId;
    private final String poNumber;
    private final LocalDate orderDate;
    private final LocalDate expectedDate;
    private final String supplierName;
    private final String supplierType;
    private final String status;
    private final int orderedUnits;
    private final int receivedUnits;
    private final double totalAmount;
    private final boolean overdue;

    public PurchaseReportRow(int poId, String poNumber, LocalDate orderDate, LocalDate expectedDate,
                             String supplierName, String supplierType, String status,
                             int orderedUnits, int receivedUnits, double totalAmount, boolean overdue) {
        this.poId = poId;
        this.poNumber = poNumber;
        this.orderDate = orderDate;
        this.expectedDate = expectedDate;
        this.supplierName = supplierName;
        this.supplierType = supplierType;
        this.status = status;
        this.orderedUnits = orderedUnits;
        this.receivedUnits = receivedUnits;
        this.totalAmount = totalAmount;
        this.overdue = overdue;
    }

    public int getPoId() {
        return poId;
    }

    public String getPoNumber() {
        return poNumber;
    }

    public LocalDate getOrderDate() {
        return orderDate;
    }

    public LocalDate getExpectedDate() {
        return expectedDate;
    }

    public String getSupplierName() {
        return supplierName;
    }

    public String getSupplierType() {
        return supplierType;
    }

    public String getStatus() {
        return status;
    }

    public int getOrderedUnits() {
        return orderedUnits;
    }

    public int getReceivedUnits() {
        return receivedUnits;
    }

    public double getTotalAmount() {
        return totalAmount;
    }

    public boolean isOverdue() {
        return overdue;
    }
}
