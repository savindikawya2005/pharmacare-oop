package com.pharmacare.model.user;

import java.util.Arrays;
import java.util.List;

public class Pharmacist extends User {
    public Pharmacist(int id, String fullName, String phone, String email,
                      String username, String passwordHash, boolean active) {
        super(id, fullName, phone, email, username, passwordHash, active);
    }

    @Override
    public String getRoleName() {
        return "PHARMACIST";
    }

    @Override
    public List<String> getAccessibleModules() {
        return Arrays.asList(
            MOD_INVENTORY,
            MOD_SUPPLIERS,
            MOD_PRESCRIPTIONS,
            MOD_REPORTS
        );
    }
}