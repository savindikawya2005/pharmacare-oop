package pharmacy.prescription;

import pharmacy.error.AccessDeniedException;
import pharmacy.error.DuplicatePrescriptionException;
import pharmacy.error.InvalidInputException;
import pharmacy.error.InvalidPrescriptionStateException;
import pharmacy.model.Customer;
import pharmacy.model.Prescription;
import pharmacy.model.PrescriptionItem;

import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;

// Interface defining the main prescription operations (Abstraction).
// Implemented by PrescriptionManager.
public interface PrescriptionOperations {

    Prescription addPrescription(String prescriptionNo, int customerId, String doctorName, String doctorLicense,
                                 String prescriptionType, String rawIssueDate, String rawExpiryDate,
                                 String diagnosis, ArrayList<PrescriptionItem> items)
            throws AccessDeniedException, InvalidInputException, DuplicatePrescriptionException, SQLException;

    ArrayList<Prescription> getAllPrescriptions() throws AccessDeniedException, SQLException;

    // Overloaded search methods (Method Overloading / Polymorphism)
    ArrayList<Prescription> findPrescriptions(String keyword) throws AccessDeniedException, SQLException;

    ArrayList<Prescription> findPrescriptions(String keyword, String statusFilter, String typeFilter)
            throws AccessDeniedException, SQLException;

    ArrayList<Prescription> getPrescriptionsByCustomer(int customerId) throws AccessDeniedException, SQLException;

    Prescription getPrescriptionById(int prescriptionId) throws AccessDeniedException, SQLException;

    void verifyPrescription(int prescriptionId, String notes)
            throws AccessDeniedException, InvalidInputException, InvalidPrescriptionStateException, SQLException;

    void rejectPrescription(int prescriptionId, String reason)
            throws AccessDeniedException, InvalidInputException, InvalidPrescriptionStateException, SQLException;

    void markDispensed(int prescriptionId)
            throws AccessDeniedException, InvalidPrescriptionStateException, SQLException;

    void deletePrescription(int prescriptionId)
            throws AccessDeniedException, InvalidPrescriptionStateException, SQLException;

    HashMap<String, Integer> countPrescriptionsByStatus() throws AccessDeniedException, SQLException;

    String exportPrescriptionSlip(int prescriptionId)
            throws AccessDeniedException, InvalidInputException, SQLException, IOException;

    String exportCustomerHistory(Customer customer)
            throws AccessDeniedException, InvalidInputException, SQLException, IOException;
}
