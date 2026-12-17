package pharmacy.model;

// Supported supplier business categories.
public enum SupplierType {

    MANUFACTURER("Manufacturer"),
    DISTRIBUTOR("Distributor"),
    WHOLESALER("Wholesaler");

    private final String label;

    SupplierType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static SupplierType fromText(String value) {
        if (value == null || value.trim().isEmpty()) {
            return DISTRIBUTOR;
        }
        String clean = value.trim().toUpperCase();
        for (SupplierType type : values()) {
            if (type.name().equals(clean) || type.label.equalsIgnoreCase(clean)) {
                return type;
            }
        }
        return DISTRIBUTOR;
    }

    @Override
    public String toString() {
        return label;
    }
}
