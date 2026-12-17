package pharmacy.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

// Abstract parent class for purchasing documents (PurchaseOrder and StockReceipt).
// Demonstrates abstraction, inheritance, and polymorphism via overridden summary methods.
public abstract class PurchaseDocument {

    private int documentId;
    private String documentNo;
    private int supplierId;
    private String supplierName;
    private LocalDate documentDate;
    private String notes;
    private String createdBy;
    private LocalDateTime createdAt;

    // Constructor 1: used when creating a new purchasing document
    public PurchaseDocument(String documentNo, int supplierId, LocalDate documentDate,
                            String notes, String createdBy) {
        this(0, documentNo, supplierId, "", documentDate, notes, createdBy, LocalDateTime.now());
    }

    // Constructor 2 (overloaded): used when loading a document from the database
    public PurchaseDocument(int documentId, String documentNo, int supplierId, String supplierName,
                            LocalDate documentDate, String notes, String createdBy, LocalDateTime createdAt) {
        this.documentId = documentId;
        this.documentNo = documentNo;
        this.supplierId = supplierId;
        this.supplierName = supplierName;
        this.documentDate = documentDate;
        this.notes = notes;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
    }

    // Abstract methods overridden by PurchaseOrder and StockReceipt
    public abstract String getDocumentType();

    public abstract String getStatusLabel();

    public abstract int getTotalUnits();

    public abstract String getDocumentSummary();

    public int getDocumentId() {
        return documentId;
    }

    public void setDocumentId(int documentId) {
        this.documentId = documentId;
    }

    public String getDocumentNo() {
        return documentNo;
    }

    public void setDocumentNo(String documentNo) {
        this.documentNo = documentNo;
    }

    public int getSupplierId() {
        return supplierId;
    }

    public void setSupplierId(int supplierId) {
        this.supplierId = supplierId;
    }

    public String getSupplierName() {
        return supplierName;
    }

    public void setSupplierName(String supplierName) {
        this.supplierName = supplierName;
    }

    public LocalDate getDocumentDate() {
        return documentDate;
    }

    public void setDocumentDate(LocalDate documentDate) {
        this.documentDate = documentDate;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
