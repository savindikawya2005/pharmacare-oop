package pharmacy.model;

// Represents one prescribed medicine line inside a prescription.
public class PrescriptionItem {

    private int itemId;
    private int prescriptionId;
    private int medicineId;
    private String medicineName;
    private String dosage;
    private int durationDays;
    private int quantity;

    // Constructor 1: used when adding a new item before saving to the database
    public PrescriptionItem(int medicineId, String medicineName, String dosage, int durationDays, int quantity) {
        this(0, 0, medicineId, medicineName, dosage, durationDays, quantity);
    }

    // Constructor 2 (overloaded): used when reading an existing item from the database
    public PrescriptionItem(int itemId, int prescriptionId, int medicineId,
                            String medicineName, String dosage, int durationDays, int quantity) {
        this.itemId = itemId;
        this.prescriptionId = prescriptionId;
        this.medicineId = medicineId;
        this.medicineName = medicineName;
        this.dosage = dosage;
        this.durationDays = durationDays;
        this.quantity = quantity;
    }

    public int getItemId() {
        return itemId;
    }

    public void setItemId(int itemId) {
        this.itemId = itemId;
    }

    public int getPrescriptionId() {
        return prescriptionId;
    }

    public void setPrescriptionId(int prescriptionId) {
        this.prescriptionId = prescriptionId;
    }

    public int getMedicineId() {
        return medicineId;
    }

    public void setMedicineId(int medicineId) {
        this.medicineId = medicineId;
    }

    public String getMedicineName() {
        return medicineName;
    }

    public void setMedicineName(String medicineName) {
        this.medicineName = medicineName;
    }

    public String getDosage() {
        return dosage;
    }

    public void setDosage(String dosage) {
        this.dosage = dosage;
    }

    public int getDurationDays() {
        return durationDays;
    }

    public void setDurationDays(int durationDays) {
        this.durationDays = durationDays;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    @Override
    public String toString() {
        return medicineName + " - " + dosage + " (" + durationDays + " days, Qty: " + quantity + ")";
    }
}
