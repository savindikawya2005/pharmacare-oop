package pharmacy.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;

// Stores details of a pharmacy customer (Member 4).
// All fields are private and accessed using getters and setters (Encapsulation).
public class Customer {

    private int customerId;
    private String fullName;
    private String phone;
    private String nic;
    private String email;
    private LocalDate dateOfBirth;
    private String address;
    private String allergies;
    private String notes;
    private boolean active;
    private LocalDateTime createdAt;

    // Constructor 1: used when adding a brand new customer
    public Customer(String fullName, String phone, String nic, String email,
                    LocalDate dateOfBirth, String address, String allergies, String notes) {
        this(0, fullName, phone, nic, email, dateOfBirth, address, allergies, notes, true, LocalDateTime.now());
    }

    // Constructor 2 (overloaded): used when loading an existing customer from MySQL
    public Customer(int customerId, String fullName, String phone, String nic, String email,
                    LocalDate dateOfBirth, String address, String allergies, String notes,
                    boolean active, LocalDateTime createdAt) {
        this.customerId = customerId;
        this.fullName = fullName;
        this.phone = phone;
        this.nic = nic;
        this.email = email;
        this.dateOfBirth = dateOfBirth;
        this.address = address;
        this.allergies = allergies;
        this.notes = notes;
        this.active = active;
        this.createdAt = createdAt;
    }

    // Calculates customer's age in years using Java Date/Time API
    public int getAge() {
        if (dateOfBirth == null) {
            return -1;
        }
        return Period.between(dateOfBirth, LocalDate.now()).getYears();
    }

    // Checks if this customer has any recorded drug allergies
    public boolean hasAllergies() {
        if (allergies == null) {
            return false;
        }
        String text = allergies.trim();
        if (text.isEmpty() || text.equalsIgnoreCase("None") || text.equalsIgnoreCase("N/A")) {
            return false;
        }
        return true;
    }

    public int getCustomerId() {
        return customerId;
    }

    public void setCustomerId(int customerId) {
        this.customerId = customerId;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getNic() {
        return nic;
    }

    public void setNic(String nic) {
        this.nic = nic;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public void setDateOfBirth(LocalDate dateOfBirth) {
        this.dateOfBirth = dateOfBirth;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getAllergies() {
        return allergies;
    }

    public void setAllergies(String allergies) {
        this.allergies = allergies;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    @Override
    public String toString() {
        return fullName + " (" + phone + ")";
    }
}
