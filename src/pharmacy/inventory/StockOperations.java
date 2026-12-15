package pharmacy.inventory;

import pharmacy.error.AccessDeniedException;
import pharmacy.error.ExpiredBatchException;
import pharmacy.error.InsufficientStockException;
import pharmacy.error.InvalidInputException;
import pharmacy.model.Medicine;
import pharmacy.model.MedicineBatch;
import pharmacy.model.MedicineCategory;
import pharmacy.model.StockAlert;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;

// Shared inventory operations used by Member 2 (Inventory), Member 3 (Sales), and Member 5 (Purchasing).
public interface StockOperations {

    ArrayList<Medicine> getAllMedicines() throws AccessDeniedException, SQLException;

    ArrayList<Medicine> findMedicines(String keyword) throws AccessDeniedException, SQLException;

    ArrayList<Medicine> findMedicines(String keyword, MedicineCategory category, String statusFilter)
            throws AccessDeniedException, SQLException;

    int getSaleableStock(int medicineId) throws AccessDeniedException, SQLException;

    ArrayList<MedicineBatch> getSaleableBatches(int medicineId) throws AccessDeniedException, SQLException;

    // Called by Member 3 inside a sales checkout database transaction
    void deductBatchStock(Connection conn, int batchId, int quantity)
            throws AccessDeniedException, InvalidInputException, ExpiredBatchException,
            InsufficientStockException, SQLException;

    // Called by Member 3 for automatic First-Expired-First-Out deduction inside a transaction
    HashMap<Integer, Integer> deductStockFefo(Connection conn, int medicineId, int quantity)
            throws AccessDeniedException, InvalidInputException, InsufficientStockException, SQLException;

    // Called by Member 5 inside a goods receipt transaction to add/increase a medicine batch
    int receiveBatchStock(Connection conn, int medicineId, String batchNo, LocalDate expiryDate, int quantity)
            throws AccessDeniedException, InvalidInputException, SQLException;

    ArrayList<StockAlert> getStockAlerts(int nearExpiryDays) throws AccessDeniedException, SQLException;
}
