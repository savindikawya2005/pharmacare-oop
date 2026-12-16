package pharmacy.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;

// Abstract parent class for all prescriptions (Abstraction & Inheritance).
// Subclasses (RegularPrescription and ControlledPrescription) override the abstract methods.
public abstract class Prescription {

    private int prescriptionId;
    private String prescriptionNo;
    private int customerId;
    private String customerName;
    private String customerAllergies;
    private String doctorName;
    private String doctorLicense;
    private LocalDate issueDate;
    private LocalDate expiryDate;
    private String diagnosis;
    private String status; // PENDING, VERIFIED, DISPENSED, REJECTED
    private String verifiedBy;
    private LocalDateTime verifiedAt;
    private String verificationNotes;
    private String createdBy;
    private LocalDateTime createdAt;
    private ArrayList<PrescriptionItem> items;

    // Constructor 1: used when creating a new prescription
    public Prescription(String prescriptionNo, int customerId, String doctorName, String doctorLicense,
                        LocalDate issueDate, LocalDate expiryDate, String diagnosis, String createdBy) {
        this(0, prescriptionNo, customerId, "", "", doctorName, doctorLicense,
                issueDate, expiryDate, diagnosis, "PENDING", null, null, null,
                createdBy, LocalDateTime.now());
    }

    // Constructor 2 (overloaded): used when loading a prescription from the database
    public Prescription(int prescriptionId, String prescriptionNo, int customerId,
                        String customerName, String customerAllergies,
                        String doctorName, String doctorLicense,
                        LocalDate issueDate, LocalDate expiryDate, String diagnosis,
                        String status, String verifiedBy, LocalDateTime verifiedAt,
                        String verificationNotes, String createdBy, LocalDateTime createdAt) {
        this.prescriptionId = prescriptionId;
        this.prescriptionNo = prescriptionNo;
        this.customerId = customerId;
        this.customerName = customerName;
        this.customerAllergies = customerAllergies;
        this.doctorName = doctorName;
        this.doctorLicense = doctorLicense;
        this.issueDate = issueDate;
        this.expiryDate = expiryDate;
        this.diagnosis = diagnosis;
        this.status = status;
        this.verifiedBy = verifiedBy;
        this.verifiedAt = verifiedAt;
        this.verificationNotes = verificationNotes;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
        this.items = new ArrayList<PrescriptionItem>();
    }

    // Abstract methods implemented differently by each subclass (Polymorphism)
    public abstract String getPrescriptionType();

    public abstract String getVerificationRule();

    public abstract boolean isRefillAllowed();

    // Helper method to create the correct subclass object based on type string
    public static Prescription createByType(String type, int prescriptionId, String prescriptionNo,
                                            int customerId, String customerName, String customerAllergies,
                                            String doctorName, String doctorLicense,
                                            LocalDate issueDate, LocalDate expiryDate, String diagnosis,
                                            String status, String verifiedBy, LocalDateTime verifiedAt,
                                            String verificationNotes, String createdBy, LocalDateTime createdAt) {
        if ("CONTROLLED".equalsIgnoreCase(type)) {
            return new ControlledPrescription(
                    prescriptionId, prescriptionNo, customerId, customerName, customerAllergies,
                    doctorName, doctorLicense, issueDate, expiryDate, diagnosis,
                    status, verifiedBy, verifiedAt, verificationNotes, createdBy, createdAt);
        } else {
            return new RegularPrescription(
                    prescriptionId, prescriptionNo, customerId, customerName, customerAllergies,
                    doctorName, doctorLicense, issueDate, expiryDate, diagnosis,
                    status, verifiedBy, verifiedAt, verificationNotes, createdBy, createdAt);
        }
    }

    // Checks if the prescription has passed its expiry date
    public boolean isExpired() {
        if (expiryDate == null) {
            return false;
        }
        return expiryDate.isBefore(LocalDate.now());
    }

    // Returns total number of medicine units across all items
    public int getTotalMedicineQuantity() {
        int total = 0;
        for (int i = 0; i < items.size(); i++) {
            total = total + items.get(i).getQuantity();
        }
        return total;
    }

    public void addItem(PrescriptionItem item) {
        if (item != null) {
            items.add(item);
        }
    }

    public ArrayList<PrescriptionItem> getItems() {
        return new ArrayList<PrescriptionItem>(items);
    }

    public void setItems(ArrayList<PrescriptionItem> newItems) {
        items.clear();
        if (newItems != null) {
            for (int i = 0; i < newItems.size(); i++) {
                items.add(newItems.get(i));
            }
        }
    }

    public int getPrescriptionId() {
        return prescriptionId;
    }

    public void setPrescriptionId(int prescriptionId) {
        this.prescriptionId = prescriptionId;
    }

    public String getPrescriptionNo() {
        return prescriptionNo;
    }

    public void setPrescriptionNo(String prescriptionNo) {
        this.prescriptionNo = prescriptionNo;
    }

    public int getCustomerId() {
        return customerId;
    }

    public void setCustomerId(int customerId) {
        this.customerId = customerId;
    }

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    public String getCustomerAllergies() {
        return customerAllergies;
    }

    public void setCustomerAllergies(String customerAllergies) {
        this.customerAllergies = customerAllergies;
    }

    public String getDoctorName() {
        return doctorName;
    }

    public void setDoctorName(String doctorName) {
        this.doctorName = doctorName;
    }

    public String getDoctorLicense() {
        return doctorLicense;
    }

    public void setDoctorLicense(String doctorLicense) {
        this.doctorLicense = doctorLicense;
    }

    public LocalDate getIssueDate() {
        return issueDate;
    }

    public void setIssueDate(LocalDate issueDate) {
        this.issueDate = issueDate;
    }

    public LocalDate getExpiryDate() {
        return expiryDate;
    }

    public void setExpiryDate(LocalDate expiryDate) {
        this.expiryDate = expiryDate;
    }

    public String getDiagnosis() {
        return diagnosis;
    }

    public void setDiagnosis(String diagnosis) {
        this.diagnosis = diagnosis;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getVerifiedBy() {
        return verifiedBy;
    }

    public void setVerifiedBy(String verifiedBy) {
        this.verifiedBy = verifiedBy;
    }

    public LocalDateTime getVerifiedAt() {
        return verifiedAt;
    }

    public void setVerifiedAt(LocalDateTime verifiedAt) {
        this.verifiedAt = verifiedAt;
    }

    public String getVerificationNotes() {
        return verificationNotes;
    }

    public void setVerificationNotes(String verificationNotes) {
        this.verificationNotes = verificationNotes;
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

    @Override
    public String toString() {
        return prescriptionNo + " [" + getPrescriptionType() + "] - " + customerName + " (" + status + ")";
    }
}
