package pharmacy.model;

import java.time.LocalDateTime;

// Represents a single invoice row inside a SalesReport.
public class SalesReportRow {

    private final int invoiceId;
    private final String invoiceNo;
    private final LocalDateTime createdAt;
    private final String customerName;
    private final String cashierUsername;
    private final String prescriptionRef;
    private final double subtotal;
    private final double discountAmount;
    private final double netTotal;
    private final double paidAmount;
    private final String status;
    private final String paymentMethods;

    public SalesReportRow(int invoiceId, String invoiceNo, LocalDateTime createdAt, String customerName,
                          String cashierUsername, String prescriptionRef, double subtotal,
                          double discountAmount, double netTotal, double paidAmount,
                          String status, String paymentMethods) {
        this.invoiceId = invoiceId;
        this.invoiceNo = invoiceNo;
        this.createdAt = createdAt;
        this.customerName = customerName;
        this.cashierUsername = cashierUsername;
        this.prescriptionRef = prescriptionRef;
        this.subtotal = subtotal;
        this.discountAmount = discountAmount;
        this.netTotal = netTotal;
        this.paidAmount = paidAmount;
        this.status = status;
        this.paymentMethods = paymentMethods;
    }

    public int getInvoiceId() {
        return invoiceId;
    }

    public String getInvoiceNo() {
        return invoiceNo;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public String getCustomerName() {
        return customerName;
    }

    public String getCashierUsername() {
        return cashierUsername;
    }

    public String getPrescriptionRef() {
        return prescriptionRef;
    }

    public double getSubtotal() {
        return subtotal;
    }

    public double getDiscountAmount() {
        return discountAmount;
    }

    public double getNetTotal() {
        return netTotal;
    }

    public double getPaidAmount() {
        return paidAmount;
    }

    public double getBalance() {
        return Math.max(0.0, netTotal - paidAmount);
    }

    public String getStatus() {
        return status;
    }

    public String getPaymentMethods() {
        return paymentMethods;
    }
}
