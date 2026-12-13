package pharmacy.model;

// Alert raised when a medicine's saleable stock drops to or below its reorder level.
public class LowStockAlert extends StockAlert {

    private final int currentStock;
    private final int reorderLevel;

    public LowStockAlert(Medicine medicine, int currentStock, int reorderLevel) {
        super(medicine);
        this.currentStock = currentStock;
        this.reorderLevel = reorderLevel;
    }

    public int getCurrentStock() {
        return currentStock;
    }

    public int getReorderLevel() {
        return reorderLevel;
    }

    @Override
    public String getAlertType() {
        return currentStock == 0 ? "OUT OF STOCK" : "LOW STOCK";
    }

    @Override
    public String getSeverity() {
        return currentStock == 0 ? "CRITICAL" : "WARNING";
    }

    @Override
    public String getDetails() {
        if (currentStock == 0) {
            return "No saleable stock left (Reorder level: " + reorderLevel + ")";
        }
        return "Saleable stock is " + currentStock + " (Reorder level: " + reorderLevel + ")";
    }
}
