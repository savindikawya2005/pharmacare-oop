-- Pharmacy Management System - Medicine & Inventory Management (Member 2)
-- Run this script in phpMyAdmin (XAMPP) or MySQL Workbench AFTER pharmacy_users.sql

CREATE DATABASE IF NOT EXISTS pharmacy_user;
USE pharmacy_user;

CREATE TABLE IF NOT EXISTS medicines (
    medicine_id INT AUTO_INCREMENT PRIMARY KEY,
    medicine_code VARCHAR(30) NOT NULL UNIQUE,
    name VARCHAR(120) NOT NULL,
    strength VARCHAR(50) NOT NULL,
    category ENUM('TABLET', 'CAPSULE', 'SYRUP', 'INJECTION', 'OINTMENT', 'DROPS', 'INHALER', 'OTHER') NOT NULL,
    manufacturer VARCHAR(100) NOT NULL,
    selling_price DECIMAL(10, 2) NOT NULL,
    reorder_level INT NOT NULL DEFAULT 20,
    prescription_required TINYINT(1) NOT NULL DEFAULT 0,
    active TINYINT(1) NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS medicine_batches (
    batch_id INT AUTO_INCREMENT PRIMARY KEY,
    medicine_id INT NOT NULL,
    batch_no VARCHAR(50) NOT NULL,
    expiry_date DATE NOT NULL,
    quantity INT NOT NULL DEFAULT 0,
    received_date DATE NOT NULL,
    active TINYINT(1) NOT NULL DEFAULT 1,
    CONSTRAINT uq_medicine_batch UNIQUE (medicine_id, batch_no),
    CONSTRAINT fk_batch_medicine FOREIGN KEY (medicine_id)
        REFERENCES medicines(medicine_id)
        ON DELETE RESTRICT
        ON UPDATE CASCADE
);

CREATE TABLE IF NOT EXISTS stock_adjustments (
    adjustment_id INT AUTO_INCREMENT PRIMARY KEY,
    batch_id INT NOT NULL,
    medicine_id INT NOT NULL,
    quantity_change INT NOT NULL,
    reason VARCHAR(200) NOT NULL,
    adjusted_by VARCHAR(50) NOT NULL,
    adjusted_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_adj_batch FOREIGN KEY (batch_id)
        REFERENCES medicine_batches(batch_id)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT fk_adj_medicine FOREIGN KEY (medicine_id)
        REFERENCES medicines(medicine_id)
        ON DELETE RESTRICT
        ON UPDATE CASCADE
);

-- Sample medicines
INSERT INTO medicines (medicine_code, name, strength, category, manufacturer, selling_price, reorder_level, prescription_required, active)
VALUES
    ('MED-101', 'Paracetamol', '500mg', 'TABLET', 'SPC Sri Lanka', 12.50, 50, 0, 1),
    ('MED-102', 'Amoxicillin', '250mg', 'CAPSULE', 'Astron Pharmaceuticals', 28.00, 40, 1, 1),
    ('MED-103', 'Cetirizine', '10mg', 'TABLET', 'Hemas Pharmaceuticals', 18.00, 30, 0, 1),
    ('MED-104', 'Metformin', '500mg', 'TABLET', 'Gamma Interpharm', 22.00, 60, 1, 1),
    ('MED-105', 'Salbutamol Inhaler', '100mcg', 'INHALER', 'GlaxoSmithKline', 950.00, 15, 1, 1),
    ('MED-106', 'Cough Relief Syrup', '100ml', 'SYRUP', 'Link Natural', 420.00, 20, 0, 1),
    ('MED-107', 'Omeprazole', '20mg', 'CAPSULE', 'Cipla', 35.00, 40, 1, 1),
    ('MED-108', 'Vitamin C', '500mg', 'TABLET', 'Mega Lifesciences', 25.00, 35, 0, 1)
ON DUPLICATE KEY UPDATE name = VALUES(name);

-- Sample batches (includes normal stock, low stock, expiring soon, and an expired batch for testing alerts)
INSERT INTO medicine_batches (medicine_id, batch_no, expiry_date, quantity, received_date, active)
SELECT m.medicine_id, b.batch_no, b.expiry_date, b.quantity, b.received_date, 1
FROM medicines m
JOIN (
    SELECT 'MED-101' AS code, 'PCM-2026-A' AS batch_no, DATE_ADD(CURDATE(), INTERVAL 365 DAY) AS expiry_date, 180 AS quantity, DATE_SUB(CURDATE(), INTERVAL 30 DAY) AS received_date
    UNION ALL
    SELECT 'MED-101', 'PCM-2025-OLD', DATE_SUB(CURDATE(), INTERVAL 15 DAY), 25, DATE_SUB(CURDATE(), INTERVAL 400 DAY)
    UNION ALL
    SELECT 'MED-102', 'AMX-2026-B', DATE_ADD(CURDATE(), INTERVAL 18 DAY), 30, DATE_SUB(CURDATE(), INTERVAL 90 DAY)
    UNION ALL
    SELECT 'MED-103', 'CET-2026-A', DATE_ADD(CURDATE(), INTERVAL 240 DAY), 85, DATE_SUB(CURDATE(), INTERVAL 20 DAY)
    UNION ALL
    SELECT 'MED-104', 'MET-2026-C', DATE_ADD(CURDATE(), INTERVAL 180 DAY), 45, DATE_SUB(CURDATE(), INTERVAL 45 DAY)
    UNION ALL
    SELECT 'MED-105', 'SAL-2026-A', DATE_ADD(CURDATE(), INTERVAL 420 DAY), 10, DATE_SUB(CURDATE(), INTERVAL 25 DAY)
    UNION ALL
    SELECT 'MED-106', 'CRS-2026-A', DATE_ADD(CURDATE(), INTERVAL 25 DAY), 12, DATE_SUB(CURDATE(), INTERVAL 60 DAY)
    UNION ALL
    SELECT 'MED-107', 'OMP-2026-A', DATE_ADD(CURDATE(), INTERVAL 300 DAY), 95, DATE_SUB(CURDATE(), INTERVAL 15 DAY)
    UNION ALL
    SELECT 'MED-108', 'VTC-2026-A', DATE_ADD(CURDATE(), INTERVAL 500 DAY), 120, DATE_SUB(CURDATE(), INTERVAL 10 DAY)
) b ON m.medicine_code = b.code
ON DUPLICATE KEY UPDATE quantity = VALUES(quantity);
