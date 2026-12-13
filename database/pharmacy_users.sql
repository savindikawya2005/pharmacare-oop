-- Pharmacy Management System - User Management & Authentication
-- Run this script in phpMyAdmin (XAMPP) or MySQL Workbench

CREATE DATABASE IF NOT EXISTS pharmacy_user;
USE pharmacy_user;

CREATE TABLE IF NOT EXISTS users (
    user_id INT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(100) NOT NULL,
    username VARCHAR(50) NOT NULL UNIQUE,
    email VARCHAR(100) NOT NULL UNIQUE,
    password_hash VARCHAR(64) NOT NULL,
    role ENUM('ADMIN', 'PHARMACIST', 'CASHIER') NOT NULL,
    active TINYINT(1) NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_login DATETIME NULL
);

-- Sample accounts (passwords are stored as SHA-256 hashes):
--   admin    / admin123   (ADMIN)
--   nimali   / pharma123  (PHARMACIST)
--   kasun    / cashier123 (CASHIER)
INSERT INTO users (full_name, username, email, password_hash, role, active)
VALUES
    ('System Administrator', 'admin', 'admin@pharmacy.lk',
     '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9', 'ADMIN', 1),
    ('Nimali Perera', 'nimali', 'nimali@pharmacy.lk',
     '1c7d7f2a7668a1de0ea8f04a0ce6ff072e14781b052c51ee506a41b05d28b5cb', 'PHARMACIST', 1),
    ('Kasun Silva', 'kasun', 'kasun@pharmacy.lk',
     'b4c94003c562bb0d89535eca77f07284fe560fd48a7cc1ed99f0a56263d616ba', 'CASHIER', 1)
ON DUPLICATE KEY UPDATE full_name = VALUES(full_name);
