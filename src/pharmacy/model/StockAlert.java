package pharmacy.model;

// Base class for inventory warnings (low stock, expired batches, and near-expiry batches).
public abstract class StockAlert {

    private final Medicine medicine;

    public StockAlert(Medicine medicine) {
        this.medicine = medicine;
    }

    public Medicine getMedicine() {
        return medicine;
    }

    public abstract String getAlertType();

    public abstract String getSeverity();

    public abstract String getDetails();

    public String getMedicineLabel() {
        return medicine.getMedicineCode() + " - " + medicine.getName() + " (" + medicine.getStrength() + ")";
    }

    @Override
    public String toString() {
        return "[" + getSeverity() + "] " + getAlertType() + ": " + getMedicineLabel() + " -> " + getDetails();
    }
}
