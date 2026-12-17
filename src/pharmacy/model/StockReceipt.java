package pharmacy.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;

// Represents a Goods Received Note (GRN) recording stock delivered against a purchase order.
public class StockReceipt extends PurchaseDocument {

    private int purchaseOrderId;
    private String poNumber;
    private String supplierInvoiceNo;
    private double totalValue;
    private final ArrayList<StockReceiptItem> items;

    // Constructor 1: used when recording a new stock receipt
    public StockReceipt(String receiptNo, int purchaseOrderId, int supplierId,
                        LocalDate receivedDate, String supplierInvoiceNo,
                        String notes, String receivedBy) {
        this(0, receiptNo, purchaseOrderId, "", supplierId, "", receivedDate,
                supplierInvoiceNo, 0.0, notes, receivedBy, LocalDateTime.now());
    }

    // Constructor 2 (overloaded): used when loading a stock receipt from MySQL
    public StockReceipt(int receiptId, String receiptNo, int purchaseOrderId, String poNumber,
                        int supplierId, String supplierName, LocalDate receivedDate,
                        String supplierInvoiceNo, double totalValue, String notes,
                        String receivedBy, LocalDateTime createdAt) {
        super(receiptId, receiptNo, supplierId, supplierName, receivedDate, notes, receivedBy, createdAt);
        this.purchaseOrderId = purchaseOrderId;
        this.poNumber = poNumber;
        this.supplierInvoiceNo = supplierInvoiceNo;
        this.totalValue = totalValue;
        this.items = new ArrayList<>();
    }

    @Override
    public String getDocumentType() {
        return "STOCK_RECEIPT";
    }

    @Override
    public String getStatusLabel() {
        return "POSTED";
    }

    @Override
    public int getTotalUnits() {
        int total = 0;
        for (StockReceiptItem item : items) {
            total += item.getReceivedQty();
        }
        return total;
    }

    @Override
    public String getDocumentSummary() {
        return String.format("%s | PO: %s | Supplier: %s | Units: %d | Value: LKR %.2f",
                getDocumentNo(), poNumber, getSupplierName(), getTotalUnits(), totalValue);
    }

    public void recalculateTotalValue() {
        double sum = 0.0;
        for (StockReceiptItem item : items) {
            sum += item.getLineTotal();
        }
        this.totalValue = Math.round(sum * 100.0) / 100.0;
    }

    public void addItem(StockReceiptItem item) {
        if (item != null) {
            items.add(item);
            recalculateTotalValue();
        }
    }

    public ArrayList<StockReceiptItem> getItems() {
        return new ArrayList<>(items);
    }

    public void setItems(ArrayList<StockReceiptItem> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
    }

    public int getPurchaseOrderId() {
        return purchaseOrderId;
    }

    public void setPurchaseOrderId(int purchaseOrderId) {
        this.purchaseOrderId = purchaseOrderId;
    }

    public String getPoNumber() {
        return poNumber;
    }

    public void setPoNumber(String poNumber) {
        this.poNumber = poNumber;
    }

    public String getSupplierInvoiceNo() {
        return supplierInvoiceNo;
    }

    public void setSupplierInvoiceNo(String supplierInvoiceNo) {
        this.supplierInvoiceNo = supplierInvoiceNo;
    }

    public double getTotalValue() {
        return totalValue;
    }

    public void setTotalValue(double totalValue) {
        this.totalValue = totalValue;
    }

    @Override
    public String toString() {
        return getDocumentNo() + " (PO: " + poNumber + ")";
    }
}
