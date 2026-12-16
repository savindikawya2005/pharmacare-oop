package pharmacy.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

// Standard doctor prescription for normal prescription medicines.
// Inherits from Prescription and overrides its abstract methods.
public class RegularPrescription extends Prescription {

    // Constructor for a new regular prescription
    public RegularPrescription(String prescriptionNo, int customerId, String doctorName, String doctorLicense,
                               LocalDate issueDate, LocalDate expiryDate, String diagnosis, String createdBy) {
        super(prescriptionNo, customerId, doctorName, doctorLicense, issueDate, expiryDate, diagnosis, createdBy);
    }

    // Constructor for loading a regular prescription from the database
    public RegularPrescription(int prescriptionId, String prescriptionNo, int customerId,
                               String customerName, String customerAllergies,
                               String doctorName, String doctorLicense,
                               LocalDate issueDate, LocalDate expiryDate, String diagnosis,
                               String status, String verifiedBy, LocalDateTime verifiedAt,
                               String verificationNotes, String createdBy, LocalDateTime createdAt) {
        super(prescriptionId, prescriptionNo, customerId, customerName, customerAllergies,
                doctorName, doctorLicense, issueDate, expiryDate, diagnosis,
                status, verifiedBy, verifiedAt, verificationNotes, createdBy, createdAt);
    }

    @Override
    public String getPrescriptionType() {
        return "REGULAR";
    }

    @Override
    public String getVerificationRule() {
        return "Standard check: verify patient allergies, medicine dosage, and valid expiry date.";
    }

    @Override
    public boolean isRefillAllowed() {
        return !isExpired();
    }
}
