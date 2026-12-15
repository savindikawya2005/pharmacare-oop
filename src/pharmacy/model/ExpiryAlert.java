package pharmacy.model;

// Alert raised for a batch that is already expired or approaching expiry.
public class ExpiryAlert extends StockAlert {

    private final MedicineBatch batch;

    public ExpiryAlert(Medicine medicine, MedicineBatch batch) {
        super(medicine);
        this.batch = batch;
    }

    public MedicineBatch getBatch() {
        return batch;
    }

    @Override
    public String getAlertType() {
        return batch.isExpired() ? "EXPIRED BATCH" : "EXPIRING SOON";
    }

    @Override
    public String getSeverity() {
        if (batch.isExpired()) {
            return "CRITICAL";
        }
        return batch.daysUntilExpiry() <= 14 ? "HIGH" : "WARNING";
    }

    @Override
    public String getDetails() {
        if (batch.isExpired()) {
            return "Batch " + batch.getBatchNo() + " expired on " + batch.getExpiryDate()
                    + " (" + batch.getQuantity() + " units unsaleable)";
        }
        return "Batch " + batch.getBatchNo() + " expires on " + batch.getExpiryDate()
                + " (" + batch.daysUntilExpiry() + " days left, Qty: " + batch.getQuantity() + ")";
    }
}
