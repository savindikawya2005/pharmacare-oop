package com.pharmacare.model.user;

import java.util.Arrays;
import java.util.List;

public class Cashier extends User {
    public Cashier(int id, String fullName, String phone, String email,
                   String username, String passwordHash, boolean active) {
        super(id, fullName, phone, email, username, passwordHash, active);
    }

    @Override
    public String getRoleName() {
        return "CASHIER";
    }

    @Override
    public List<String> getAccessibleModules() {
        return Arrays.asList(
            MOD_BILLING,
            MOD_INVENTORY
        );
    }
}