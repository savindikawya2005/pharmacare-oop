package pharmacy.model;

import java.time.LocalDateTime;

// Domain model representing a pharmaceutical supplier.
public class Supplier {

    private int supplierId;
    private String supplierCode;
    private String companyName;
    private String contactPerson;
    private String phone;
    private String email;
    private String address;
    private SupplierType supplierType;
    private String paymentTerms;
    private String notes;
    private boolean active;
    private LocalDateTime createdAt;

    // Constructor 1: used when registering a new supplier
    public Supplier(String supplierCode, String companyName, String contactPerson, String phone,
                    String email, String address, SupplierType supplierType,
                    String paymentTerms, String notes) {
        this(0, supplierCode, companyName, contactPerson, phone, email, address,
                supplierType, paymentTerms, notes, true, LocalDateTime.now());
    }

    // Constructor 2 (overloaded): used when loading a supplier from MySQL
    public Supplier(int supplierId, String supplierCode, String companyName, String contactPerson,
                    String phone, String email, String address, SupplierType supplierType,
                    String paymentTerms, String notes, boolean active, LocalDateTime createdAt) {
        this.supplierId = supplierId;
        this.supplierCode = supplierCode;
        this.companyName = companyName;
        this.contactPerson = contactPerson;
        this.phone = phone;
        this.email = email;
        this.address = address;
        this.supplierType = supplierType != null ? supplierType : SupplierType.DISTRIBUTOR;
        this.paymentTerms = paymentTerms;
        this.notes = notes;
        this.active = active;
        this.createdAt = createdAt;
    }

    public int getSupplierId() {
        return supplierId;
    }

    public void setSupplierId(int supplierId) {
        this.supplierId = supplierId;
    }

    public String getSupplierCode() {
        return supplierCode;
    }

    public void setSupplierCode(String supplierCode) {
        this.supplierCode = supplierCode;
    }

    public String getCompanyName() {
        return companyName;
    }

    public void setCompanyName(String companyName) {
        this.companyName = companyName;
    }

    public String getContactPerson() {
        return contactPerson;
    }

    public void setContactPerson(String contactPerson) {
        this.contactPerson = contactPerson;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public SupplierType getSupplierType() {
        return supplierType;
    }

    public void setSupplierType(SupplierType supplierType) {
        this.supplierType = supplierType != null ? supplierType : SupplierType.DISTRIBUTOR;
    }

    public String getPaymentTerms() {
        return paymentTerms;
    }

    public void setPaymentTerms(String paymentTerms) {
        this.paymentTerms = paymentTerms;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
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

    public String getDisplayName() {
        return supplierCode + " - " + companyName;
    }

    @Override
    public String toString() {
        return getDisplayName() + (active ? "" : " (Inactive)");
    }
}
