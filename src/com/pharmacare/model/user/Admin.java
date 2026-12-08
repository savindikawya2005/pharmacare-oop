package com.pharmacare.model.user;

import java.util.Arrays;
import java.util.List;

public class Admin extends User {
    public Admin(int id, String fullName, String phone, String email,
                 String username, String passwordHash, boolean active) {
        super(id, fullName, phone, email, username, passwordHash, active);
    }

    @Override
    public String getRoleName() {
        return "ADMIN";
    }

    @Override
    public List<String> getAccessibleModules() {
        return Arrays.asList(
            MOD_INVENTORY,
            MOD_SUPPLIERS,
            MOD_PRESCRIPTIONS,
            MOD_BILLING,
            MOD_USERS,
            MOD_REPORTS
        );
    }
}