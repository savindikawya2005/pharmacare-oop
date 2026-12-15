package pharmacy.sales;

import pharmacy.error.AccessDeniedException;
import pharmacy.error.DuplicateInvoiceException;
import pharmacy.error.ExpiredBatchException;
import pharmacy.error.InsufficientStockException;
import pharmacy.error.InvalidInputException;
import pharmacy.error.PaymentException;
import pharmacy.model.Invoice;
import pharmacy.model.InvoiceStatus;
import pharmacy.model.Payment;
import pharmacy.model.PaymentMethod;
import pharmacy.model.SaleItem;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;

// Core billing and sales contract for Member 3 (Sales & Billing).
public interface SalesOperations {

    Invoice createSale(String customerName, String customerPhone, String prescriptionRef,
                       String rawDiscountPercent, String notes, ArrayList<SaleItem> cartItems,
                       PaymentMethod paymentMethod, String rawAmountTendered,
                       String paymentReference, boolean allowPartial)
            throws AccessDeniedException, InvalidInputException, DuplicateInvoiceException,
            InsufficientStockException, ExpiredBatchException, PaymentException, SQLException;

    ArrayList<Invoice> getAllInvoices() throws AccessDeniedException, SQLException;

    ArrayList<Invoice> findInvoices(String keyword) throws AccessDeniedException, SQLException;

    ArrayList<Invoice> findInvoices(String keyword, InvoiceStatus status, PaymentMethod method,
                                    LocalDate fromDate, LocalDate toDate)
            throws AccessDeniedException, SQLException;

    Invoice getInvoiceDetails(int invoiceId) throws AccessDeniedException, InvalidInputException, SQLException;

    Payment recordPayment(int invoiceId, PaymentMethod method, String rawTendered, String referenceNo)
            throws AccessDeniedException, InvalidInputException, PaymentException, SQLException;

    void voidInvoice(int invoiceId, String reason)
            throws AccessDeniedException, InvalidInputException, PaymentException, SQLException;
}
