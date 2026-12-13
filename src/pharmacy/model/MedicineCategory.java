package pharmacy.model;

// Supported dosage form / category types for medicines in the pharmacy.
public enum MedicineCategory {

    TABLET("Tablet"),
    CAPSULE("Capsule"),
    SYRUP("Syrup"),
    INJECTION("Injection"),
    OINTMENT("Ointment"),
    DROPS("Drops"),
    INHALER("Inhaler"),
    OTHER("Other");

    private final String label;

    MedicineCategory(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static MedicineCategory fromText(String value) {
        if (value == null || value.trim().isEmpty()) {
            return OTHER;
        }
        String clean = value.trim().toUpperCase();
        for (MedicineCategory category : values()) {
            if (category.name().equals(clean) || category.label.equalsIgnoreCase(clean)) {
                return category;
            }
        }
        return OTHER;
    }

    @Override
    public String toString() {
        return label;
    }
}
