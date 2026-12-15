-- Pharmacy Management System - Sales & Billing (Member 3)
-- Run this script in phpMyAdmin (XAMPP) or MySQL Workbench AFTER pharmacy_users.sql and pharmacy_inventory.sql

CREATE DATABASE IF NOT EXISTS pharmacy_user;
USE pharmacy_user;

CREATE TABLE IF NOT EXISTS invoices (
    invoice_id INT AUTO_INCREMENT PRIMARY KEY,
    invoice_no VARCHAR(30) NOT NULL UNIQUE,
    customer_name VARCHAR(100) NOT NULL,
    customer_phone VARCHAR(20) NULL,
    prescription_ref VARCHAR(50) NULL,
    cashier_id INT NOT NULL,
    cashier_username VARCHAR(50) NOT NULL,
    subtotal DECIMAL(10, 2) NOT NULL,
    discount_percent DECIMAL(5, 2) NOT NULL DEFAULT 0.00,
    discount_amount DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    net_total DECIMAL(10, 2) NOT NULL,
    paid_amount DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    status ENUM('PENDING', 'PARTIAL', 'PAID', 'VOIDED') NOT NULL DEFAULT 'PAID',
    notes VARCHAR(255) NULL,
    void_reason VARCHAR(200) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    voided_at DATETIME NULL,
    voided_by VARCHAR(50) NULL,
    CONSTRAINT fk_invoice_cashier FOREIGN KEY (cashier_id)
        REFERENCES users(user_id)
        ON DELETE RESTRICT
        ON UPDATE CASCADE
);

CREATE TABLE IF NOT EXISTS invoice_items (
    item_id INT AUTO_INCREMENT PRIMARY KEY,
    invoice_id INT NOT NULL,
    medicine_id INT NOT NULL,
    medicine_code VARCHAR(30) NOT NULL,
    medicine_name VARCHAR(120) NOT NULL,
    unit_price DECIMAL(10, 2) NOT NULL,
    quantity INT NOT NULL,
    line_total DECIMAL(10, 2) NOT NULL,
    CONSTRAINT fk_item_invoice FOREIGN KEY (invoice_id)
        REFERENCES invoices(invoice_id)
        ON DELETE CASCADE
        ON UPDATE CASCADE,
    CONSTRAINT fk_item_medicine FOREIGN KEY (medicine_id)
        REFERENCES medicines(medicine_id)
        ON DELETE RESTRICT
        ON UPDATE CASCADE
);

CREATE TABLE IF NOT EXISTS invoice_item_batches (
    allocation_id INT AUTO_INCREMENT PRIMARY KEY,
    item_id INT NOT NULL,
    batch_id INT NOT NULL,
    batch_no VARCHAR(50) NOT NULL,
    quantity_deducted INT NOT NULL,
    CONSTRAINT fk_alloc_item FOREIGN KEY (item_id)
        REFERENCES invoice_items(item_id)
        ON DELETE CASCADE
        ON UPDATE CASCADE,
    CONSTRAINT fk_alloc_batch FOREIGN KEY (batch_id)
        REFERENCES medicine_batches(batch_id)
        ON DELETE RESTRICT
        ON UPDATE CASCADE
);

CREATE TABLE IF NOT EXISTS payments (
    payment_id INT AUTO_INCREMENT PRIMARY KEY,
    invoice_id INT NOT NULL,
    payment_method ENUM('CASH', 'CARD', 'BANK_TRANSFER') NOT NULL,
    amount_tendered DECIMAL(10, 2) NOT NULL,
    amount_applied DECIMAL(10, 2) NOT NULL,
    change_given DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    reference_no VARCHAR(60) NULL,
    received_by VARCHAR(50) NOT NULL,
    paid_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_payment_invoice FOREIGN KEY (invoice_id)
        REFERENCES invoices(invoice_id)
        ON DELETE CASCADE
        ON UPDATE CASCADE
);

-- Sample invoices (safe to re-run)
INSERT INTO invoices (
    invoice_no, customer_name, customer_phone, prescription_ref,
    cashier_id, cashier_username, subtotal, discount_percent, discount_amount,
    net_total, paid_amount, status, notes, created_at
)
SELECT
    'INV-2026-0001', 'Kamal Jayawardena', '0771234567', NULL,
    u.user_id, u.username, 305.00, 0.00, 0.00,
    305.00, 305.00, 'PAID', 'Counter sale', DATE_SUB(NOW(), INTERVAL 2 DAY)
FROM users u
WHERE u.username = 'kasun'
  AND NOT EXISTS (SELECT 1 FROM invoices WHERE invoice_no = 'INV-2026-0001');

INSERT INTO invoices (
    invoice_no, customer_name, customer_phone, prescription_ref,
    cashier_id, cashier_username, subtotal, discount_percent, discount_amount,
    net_total, paid_amount, status, notes, created_at
)
SELECT
    'INV-2026-0002', 'Sanduni Fernando', '0719876543', 'RX-2026-104',
    u.user_id, u.username, 1230.00, 5.00, 61.50,
    1168.50, 1168.50, 'PAID', '5% senior citizen discount', DATE_SUB(NOW(), INTERVAL 1 DAY)
FROM users u
WHERE u.username = 'kasun'
  AND NOT EXISTS (SELECT 1 FROM invoices WHERE invoice_no = 'INV-2026-0002');

INSERT INTO invoices (
    invoice_no, customer_name, customer_phone, prescription_ref,
    cashier_id, cashier_username, subtotal, discount_percent, discount_amount,
    net_total, paid_amount, status, notes, created_at
)
SELECT
    'INV-2026-0003', 'Ruwan Bandara', '0764567890', NULL,
    u.user_id, u.username, 520.00, 0.00, 0.00,
    520.00, 300.00, 'PARTIAL', 'Balance to be settled on pickup', NOW()
FROM users u
WHERE u.username = 'admin'
  AND NOT EXISTS (SELECT 1 FROM invoices WHERE invoice_no = 'INV-2026-0003');

-- Sample invoice items for INV-2026-0001
INSERT INTO invoice_items (invoice_id, medicine_id, medicine_code, medicine_name, unit_price, quantity, line_total)
SELECT i.invoice_id, m.medicine_id, m.medicine_code, CONCAT(m.name, ' (', m.strength, ')'), 12.50, 10, 125.00
FROM invoices i
JOIN medicines m ON m.medicine_code = 'MED-101'
WHERE i.invoice_no = 'INV-2026-0001'
  AND NOT EXISTS (SELECT 1 FROM invoice_items ii WHERE ii.invoice_id = i.invoice_id AND ii.medicine_code = 'MED-101');

INSERT INTO invoice_items (invoice_id, medicine_id, medicine_code, medicine_name, unit_price, quantity, line_total)
SELECT i.invoice_id, m.medicine_id, m.medicine_code, CONCAT(m.name, ' (', m.strength, ')'), 18.00, 10, 180.00
FROM invoices i
JOIN medicines m ON m.medicine_code = 'MED-103'
WHERE i.invoice_no = 'INV-2026-0001'
  AND NOT EXISTS (SELECT 1 FROM invoice_items ii WHERE ii.invoice_id = i.invoice_id AND ii.medicine_code = 'MED-103');

-- Sample invoice items for INV-2026-0002
INSERT INTO invoice_items (invoice_id, medicine_id, medicine_code, medicine_name, unit_price, quantity, line_total)
SELECT i.invoice_id, m.medicine_id, m.medicine_code, CONCAT(m.name, ' (', m.strength, ')'), 28.00, 10, 280.00
FROM invoices i
JOIN medicines m ON m.medicine_code = 'MED-102'
WHERE i.invoice_no = 'INV-2026-0002'
  AND NOT EXISTS (SELECT 1 FROM invoice_items ii WHERE ii.invoice_id = i.invoice_id AND ii.medicine_code = 'MED-102');

INSERT INTO invoice_items (invoice_id, medicine_id, medicine_code, medicine_name, unit_price, quantity, line_total)
SELECT i.invoice_id, m.medicine_id, m.medicine_code, CONCAT(m.name, ' (', m.strength, ')'), 950.00, 1, 950.00
FROM invoices i
JOIN medicines m ON m.medicine_code = 'MED-105'
WHERE i.invoice_no = 'INV-2026-0002'
  AND NOT EXISTS (SELECT 1 FROM invoice_items ii WHERE ii.invoice_id = i.invoice_id AND ii.medicine_code = 'MED-105');

-- Sample invoice items for INV-2026-0003
INSERT INTO invoice_items (invoice_id, medicine_id, medicine_code, medicine_name, unit_price, quantity, line_total)
SELECT i.invoice_id, m.medicine_id, m.medicine_code, CONCAT(m.name, ' (', m.strength, ')'), 420.00, 1, 420.00
FROM invoices i
JOIN medicines m ON m.medicine_code = 'MED-106'
WHERE i.invoice_no = 'INV-2026-0003'
  AND NOT EXISTS (SELECT 1 FROM invoice_items ii WHERE ii.invoice_id = i.invoice_id AND ii.medicine_code = 'MED-106');

INSERT INTO invoice_items (invoice_id, medicine_id, medicine_code, medicine_name, unit_price, quantity, line_total)
SELECT i.invoice_id, m.medicine_id, m.medicine_code, CONCAT(m.name, ' (', m.strength, ')'), 25.00, 4, 100.00
FROM invoices i
JOIN medicines m ON m.medicine_code = 'MED-108'
WHERE i.invoice_no = 'INV-2026-0003'
  AND NOT EXISTS (SELECT 1 FROM invoice_items ii WHERE ii.invoice_id = i.invoice_id AND ii.medicine_code = 'MED-108');

-- Sample batch allocations for seeded items
INSERT INTO invoice_item_batches (item_id, batch_id, batch_no, quantity_deducted)
SELECT ii.item_id, b.batch_id, b.batch_no, ii.quantity
FROM invoice_items ii
JOIN invoices i ON ii.invoice_id = i.invoice_id
JOIN medicine_batches b ON b.medicine_id = ii.medicine_id AND b.batch_no = 'PCM-2026-A'
WHERE i.invoice_no = 'INV-2026-0001'
  AND ii.medicine_code = 'MED-101'
  AND NOT EXISTS (SELECT 1 FROM invoice_item_batches ib WHERE ib.item_id = ii.item_id);

INSERT INTO invoice_item_batches (item_id, batch_id, batch_no, quantity_deducted)
SELECT ii.item_id, b.batch_id, b.batch_no, ii.quantity
FROM invoice_items ii
JOIN invoices i ON ii.invoice_id = i.invoice_id
JOIN medicine_batches b ON b.medicine_id = ii.medicine_id AND b.batch_no = 'CET-2026-A'
WHERE i.invoice_no = 'INV-2026-0001'
  AND ii.medicine_code = 'MED-103'
  AND NOT EXISTS (SELECT 1 FROM invoice_item_batches ib WHERE ib.item_id = ii.item_id);

INSERT INTO invoice_item_batches (item_id, batch_id, batch_no, quantity_deducted)
SELECT ii.item_id, b.batch_id, b.batch_no, ii.quantity
FROM invoice_items ii
JOIN invoices i ON ii.invoice_id = i.invoice_id
JOIN medicine_batches b ON b.medicine_id = ii.medicine_id AND b.batch_no = 'AMX-2026-B'
WHERE i.invoice_no = 'INV-2026-0002'
  AND ii.medicine_code = 'MED-102'
  AND NOT EXISTS (SELECT 1 FROM invoice_item_batches ib WHERE ib.item_id = ii.item_id);

INSERT INTO invoice_item_batches (item_id, batch_id, batch_no, quantity_deducted)
SELECT ii.item_id, b.batch_id, b.batch_no, ii.quantity
FROM invoice_items ii
JOIN invoices i ON ii.invoice_id = i.invoice_id
JOIN medicine_batches b ON b.medicine_id = ii.medicine_id AND b.batch_no = 'SAL-2026-A'
WHERE i.invoice_no = 'INV-2026-0002'
  AND ii.medicine_code = 'MED-105'
  AND NOT EXISTS (SELECT 1 FROM invoice_item_batches ib WHERE ib.item_id = ii.item_id);

INSERT INTO invoice_item_batches (item_id, batch_id, batch_no, quantity_deducted)
SELECT ii.item_id, b.batch_id, b.batch_no, ii.quantity
FROM invoice_items ii
JOIN invoices i ON ii.invoice_id = i.invoice_id
JOIN medicine_batches b ON b.medicine_id = ii.medicine_id AND b.batch_no = 'CRS-2026-A'
WHERE i.invoice_no = 'INV-2026-0003'
  AND ii.medicine_code = 'MED-106'
  AND NOT EXISTS (SELECT 1 FROM invoice_item_batches ib WHERE ib.item_id = ii.item_id);

INSERT INTO invoice_item_batches (item_id, batch_id, batch_no, quantity_deducted)
SELECT ii.item_id, b.batch_id, b.batch_no, ii.quantity
FROM invoice_items ii
JOIN invoices i ON ii.invoice_id = i.invoice_id
JOIN medicine_batches b ON b.medicine_id = ii.medicine_id AND b.batch_no = 'VTC-2026-A'
WHERE i.invoice_no = 'INV-2026-0003'
  AND ii.medicine_code = 'MED-108'
  AND NOT EXISTS (SELECT 1 FROM invoice_item_batches ib WHERE ib.item_id = ii.item_id);

-- Sample payments
INSERT INTO payments (invoice_id, payment_method, amount_tendered, amount_applied, change_given, reference_no, received_by, paid_at)
SELECT i.invoice_id, 'CASH', 500.00, 305.00, 195.00, NULL, 'kasun', DATE_SUB(NOW(), INTERVAL 2 DAY)
FROM invoices i
WHERE i.invoice_no = 'INV-2026-0001'
  AND NOT EXISTS (SELECT 1 FROM payments p WHERE p.invoice_id = i.invoice_id);

INSERT INTO payments (invoice_id, payment_method, amount_tendered, amount_applied, change_given, reference_no, received_by, paid_at)
SELECT i.invoice_id, 'CARD', 1168.50, 1168.50, 0.00, 'POS-4821', 'kasun', DATE_SUB(NOW(), INTERVAL 1 DAY)
FROM invoices i
WHERE i.invoice_no = 'INV-2026-0002'
  AND NOT EXISTS (SELECT 1 FROM payments p WHERE p.invoice_id = i.invoice_id);

INSERT INTO payments (invoice_id, payment_method, amount_tendered, amount_applied, change_given, reference_no, received_by, paid_at)
SELECT i.invoice_id, 'CASH', 300.00, 300.00, 0.00, NULL, 'admin', NOW()
FROM invoices i
WHERE i.invoice_no = 'INV-2026-0003'
  AND NOT EXISTS (SELECT 1 FROM payments p WHERE p.invoice_id = i.invoice_id);
