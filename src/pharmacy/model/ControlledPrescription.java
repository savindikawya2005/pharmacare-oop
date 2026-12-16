package pharmacy.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

// Controlled/restricted prescription that requires stricter verification rules.
// Inherits from Prescription and overrides its abstract methods.
public class ControlledPrescription extends Prescription {

    // Constructor for a new controlled prescription
    public ControlledPrescription(String prescriptionNo, int customerId, String doctorName, String doctorLicense,
                                  LocalDate issueDate, LocalDate expiryDate, String diagnosis, String createdBy) {
        super(prescriptionNo, customerId, doctorName, doctorLicense, issueDate, expiryDate, diagnosis, createdBy);
    }

    // Constructor for loading a controlled prescription from the database
    public ControlledPrescription(int prescriptionId, String prescriptionNo, int customerId,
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
        return "CONTROLLED";
    }

    @Override
    public String getVerificationRule() {
        return "Strict check: doctor SLMC license required, verify customer NIC & allergies, NO refills allowed.";
    }

    @Override
    public boolean isRefillAllowed() {
        return false;
    }
}
