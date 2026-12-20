package pharmacy.model;

// Supported report categories in the Reports & Dashboard module.
public enum ReportType {
    SALES("Sales & Billing"),
    INVENTORY("Inventory & Stock"),
    PURCHASE("Supplier & Purchase");

    private final String label;

    ReportType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    @Override
    public String toString() {
        return label;
    }
}
