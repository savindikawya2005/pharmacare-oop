package pharmacy.supplier;

import pharmacy.error.AccessDeniedException;
import pharmacy.error.DuplicatePurchaseOrderException;
import pharmacy.error.InvalidInputException;
import pharmacy.error.InvalidPurchaseStateException;
import pharmacy.model.PurchaseOrder;
import pharmacy.model.PurchaseOrderItem;
import pharmacy.model.StockReceipt;
import pharmacy.model.StockReceiptItem;

import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;

// Interface defining purchase order and stock receipt operations (Abstraction).
public interface PurchaseOperations {

    PurchaseOrder createPurchaseOrder(String poNumber, int supplierId, String rawOrderDate,
                                      String rawExpectedDate, String notes,
                                      ArrayList<PurchaseOrderItem> items)
            throws AccessDeniedException, InvalidInputException, DuplicatePurchaseOrderException, SQLException;

    ArrayList<PurchaseOrder> getAllPurchaseOrders() throws AccessDeniedException, SQLException;

    // Overloaded search methods (Polymorphism)
    ArrayList<PurchaseOrder> findPurchaseOrders(String keyword) throws AccessDeniedException, SQLException;

    ArrayList<PurchaseOrder> findPurchaseOrders(String keyword, String statusFilter, int supplierId)
            throws AccessDeniedException, SQLException;

    PurchaseOrder getPurchaseOrderById(int poId) throws AccessDeniedException, SQLException;

    void approvePurchaseOrder(int poId)
            throws AccessDeniedException, InvalidPurchaseStateException, SQLException;

    void cancelPurchaseOrder(int poId, String reason)
            throws AccessDeniedException, InvalidInputException, InvalidPurchaseStateException, SQLException;

    void deletePurchaseOrder(int poId)
            throws AccessDeniedException, InvalidPurchaseStateException, SQLException;

    StockReceipt receiveStock(String receiptNo, int poId, String rawReceivedDate,
                              String supplierInvoiceNo, String notes,
                              ArrayList<StockReceiptItem> receivedItems)
            throws AccessDeniedException, InvalidInputException, DuplicatePurchaseOrderException,
            InvalidPurchaseStateException, SQLException;

    ArrayList<StockReceipt> getAllStockReceipts() throws AccessDeniedException, SQLException;

    ArrayList<StockReceipt> getStockReceiptsForOrder(int poId) throws AccessDeniedException, SQLException;

    HashMap<String, Integer> countOrdersByStatus() throws AccessDeniedException, SQLException;

    String exportPurchaseOrderSlip(int poId)
            throws AccessDeniedException, InvalidInputException, SQLException, IOException;

    String exportStockReceiptNote(int receiptId)
            throws AccessDeniedException, InvalidInputException, SQLException, IOException;
}
