package com.pharmacare.model.user;

import com.pharmacare.model.base.Person;
import java.util.List;

public abstract class User extends Person {
    public static final String MOD_INVENTORY = "Inventory & Batches";
    public static final String MOD_SUPPLIERS = "Suppliers & Restock";
    public static final String MOD_PRESCRIPTIONS = "Patients & Prescriptions";
    public static final String MOD_BILLING = "POS & Billing";
    public static final String MOD_USERS = "User Management";
    public static final String MOD_REPORTS = "Reports & Audit Logs";

    private String username;
    private String passwordHash;
    private boolean active;

    protected User(int id, String fullName, String phone, String email,
                   String username, String passwordHash, boolean active) {
        super(id, fullName, phone, email);
        this.username = username;
        this.passwordHash = passwordHash;
        this.active = active;
    }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    // Polymorphic methods overridden by Admin, Pharmacist, Cashier
    public abstract String getRoleName();
    public abstract List<String> getAccessibleModules();

    public boolean canAccess(String moduleName) {
        return getAccessibleModules().contains(moduleName);
    }
}