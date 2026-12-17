-- Pharmacy Management System - Supplier & Purchase Management (Member 5)
-- Run this script in phpMyAdmin (XAMPP) or MySQL Workbench AFTER pharmacy_users.sql and pharmacy_inventory.sql

CREATE DATABASE IF NOT EXISTS pharmacy_user;
USE pharmacy_user;

-- Table 1: Suppliers
CREATE TABLE IF NOT EXISTS suppliers (
    supplier_id INT AUTO_INCREMENT PRIMARY KEY,
    supplier_code VARCHAR(30) NOT NULL UNIQUE,
    company_name VARCHAR(120) NOT NULL,
    contact_person VARCHAR(100) NOT NULL,
    phone VARCHAR(20) NOT NULL UNIQUE,
    email VARCHAR(100) NULL,
    address VARCHAR(200) NULL,
    supplier_type ENUM('MANUFACTURER', 'DISTRIBUTOR', 'WHOLESALER') NOT NULL DEFAULT 'DISTRIBUTOR',
    payment_terms VARCHAR(80) NULL,
    notes VARCHAR(255) NULL,
    active TINYINT(1) NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Table 2: Purchase Orders
CREATE TABLE IF NOT EXISTS purchase_orders (
    po_id INT AUTO_INCREMENT PRIMARY KEY,
    po_number VARCHAR(30) NOT NULL UNIQUE,
    supplier_id INT NOT NULL,
    order_date DATE NOT NULL,
    expected_date DATE NULL,
    status ENUM('PENDING', 'ORDERED', 'PARTIAL', 'RECEIVED', 'CANCELLED') NOT NULL DEFAULT 'PENDING',
    total_amount DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    notes VARCHAR(255) NULL,
    approved_by VARCHAR(50) NULL,
    approved_at DATETIME NULL,
    created_by VARCHAR(50) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_po_supplier FOREIGN KEY (supplier_id)
        REFERENCES suppliers(supplier_id)
        ON DELETE RESTRICT
        ON UPDATE CASCADE
);

-- Table 3: Purchase Order Line Items
CREATE TABLE IF NOT EXISTS purchase_order_items (
    po_item_id INT AUTO_INCREMENT PRIMARY KEY,
    po_id INT NOT NULL,
    medicine_id INT NOT NULL,
    medicine_code VARCHAR(30) NOT NULL,
    medicine_name VARCHAR(150) NOT NULL,
    ordered_qty INT NOT NULL,
    received_qty INT NOT NULL DEFAULT 0,
    unit_cost DECIMAL(10, 2) NOT NULL,
    line_total DECIMAL(12, 2) NOT NULL,
    CONSTRAINT fk_po_item_po FOREIGN KEY (po_id)
        REFERENCES purchase_orders(po_id)
        ON DELETE CASCADE
        ON UPDATE CASCADE,
    CONSTRAINT fk_po_item_medicine FOREIGN KEY (medicine_id)
        REFERENCES medicines(medicine_id)
        ON DELETE RESTRICT
        ON UPDATE CASCADE
);

-- Table 4: Stock Receipts (Goods Received Notes)
CREATE TABLE IF NOT EXISTS stock_receipts (
    receipt_id INT AUTO_INCREMENT PRIMARY KEY,
    receipt_no VARCHAR(30) NOT NULL UNIQUE,
    po_id INT NOT NULL,
    supplier_id INT NOT NULL,
    received_date DATE NOT NULL,
    supplier_invoice_no VARCHAR(60) NULL,
    total_value DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    notes VARCHAR(255) NULL,
    received_by VARCHAR(50) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_grn_po FOREIGN KEY (po_id)
        REFERENCES purchase_orders(po_id)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT fk_grn_supplier FOREIGN KEY (supplier_id)
        REFERENCES suppliers(supplier_id)
        ON DELETE RESTRICT
        ON UPDATE CASCADE
);

-- Table 5: Stock Receipt Line Items (linked to inventory batches)
CREATE TABLE IF NOT EXISTS stock_receipt_items (
    receipt_item_id INT AUTO_INCREMENT PRIMARY KEY,
    receipt_id INT NOT NULL,
    po_item_id INT NOT NULL,
    medicine_id INT NOT NULL,
    medicine_name VARCHAR(150) NOT NULL,
    batch_id INT NULL,
    batch_no VARCHAR(50) NOT NULL,
    expiry_date DATE NOT NULL,
    received_qty INT NOT NULL,
    unit_cost DECIMAL(10, 2) NOT NULL,
    line_total DECIMAL(12, 2) NOT NULL,
    CONSTRAINT fk_grn_item_receipt FOREIGN KEY (receipt_id)
        REFERENCES stock_receipts(receipt_id)
        ON DELETE CASCADE
        ON UPDATE CASCADE,
    CONSTRAINT fk_grn_item_po_item FOREIGN KEY (po_item_id)
        REFERENCES purchase_order_items(po_item_id)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT fk_grn_item_medicine FOREIGN KEY (medicine_id)
        REFERENCES medicines(medicine_id)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT fk_grn_item_batch FOREIGN KEY (batch_id)
        REFERENCES medicine_batches(batch_id)
        ON DELETE SET NULL
        ON UPDATE CASCADE
);

-- Sample suppliers (safe to re-run)
INSERT INTO suppliers (
    supplier_code, company_name, contact_person, phone, email, address,
    supplier_type, payment_terms, notes, active
)
VALUES
    ('SUP-101', 'State Pharmaceuticals Corp', 'Rohan Wijeratne', '0112691234', 'orders@spc.lk',
     '75 Sir Baron Jayatilaka Mawatha, Colombo 01', 'MANUFACTURER', 'Net 30 Days',
     'Primary supplier for essential tablets and syrups', 1),
    ('SUP-102', 'Hemas Pharmaceuticals (Pvt) Ltd', 'Dilshan Perera', '0114731888', 'supply@hemaspharma.lk',
     '36 Bristol Street, Colombo 01', 'DISTRIBUTOR', 'Net 15 Days',
     'Fast delivery for antibiotics and OTC items', 1),
    ('SUP-103', 'Sunshine Healthcare Lanka', 'Kavindi Silva', '0114702400', 'sales@sunshinehealth.lk',
     '461 T.B. Jayah Mawatha, Colombo 10', 'WHOLESALER', 'Net 30 Days',
     'Inhalers, diabetic care, and respiratory stock', 1),
    ('SUP-104', 'Astron Lanka Distributors', 'Nuwan Jayasinghe', '0112636751', 'dispatch@astron.lk',
     '688 Galle Road, Ratmalana', 'DISTRIBUTOR', 'Cash on Delivery',
     'Local capsules and vitamin supplements', 1),
    ('SUP-105', 'Lanka MedImports Ltd', 'Tharindu Mendis', '0112854321', 'info@medimports.lk',
     '19 Nawala Road, Nugegoda', 'WHOLESALER', 'Advance Payment',
     'Inactive supplier kept for historical orders', 0)
ON DUPLICATE KEY UPDATE company_name = VALUES(company_name);

-- Sample Purchase Orders (RECEIVED, PARTIAL, ORDERED, PENDING, CANCELLED)
INSERT INTO purchase_orders (
    po_number, supplier_id, order_date, expected_date, status, total_amount,
    notes, approved_by, approved_at, created_by, created_at
)
SELECT
    'PO-2026-101', s.supplier_id, DATE_SUB(CURDATE(), INTERVAL 18 DAY), DATE_SUB(CURDATE(), INTERVAL 12 DAY),
    'RECEIVED', 2550.00, 'Monthly paracetamol and cetirizine restock',
    'admin', DATE_SUB(NOW(), INTERVAL 17 DAY), 'nimali', DATE_SUB(NOW(), INTERVAL 18 DAY)
FROM suppliers s
WHERE s.supplier_code = 'SUP-101'
  AND NOT EXISTS (SELECT 1 FROM purchase_orders WHERE po_number = 'PO-2026-101');

INSERT INTO purchase_orders (
    po_number, supplier_id, order_date, expected_date, status, total_amount,
    notes, approved_by, approved_at, created_by, created_at
)
SELECT
    'PO-2026-102', s.supplier_id, DATE_SUB(CURDATE(), INTERVAL 6 DAY), DATE_ADD(CURDATE(), INTERVAL 2 DAY),
    'PARTIAL', 4200.00, 'Urgent antibiotics and gastric capsule replenishment',
    'admin', DATE_SUB(NOW(), INTERVAL 5 DAY), 'nimali', DATE_SUB(NOW(), INTERVAL 6 DAY)
FROM suppliers s
WHERE s.supplier_code = 'SUP-102'
  AND NOT EXISTS (SELECT 1 FROM purchase_orders WHERE po_number = 'PO-2026-102');

INSERT INTO purchase_orders (
    po_number, supplier_id, order_date, expected_date, status, total_amount,
    notes, approved_by, approved_at, created_by, created_at
)
SELECT
    'PO-2026-103', s.supplier_id, DATE_SUB(CURDATE(), INTERVAL 2 DAY), DATE_ADD(CURDATE(), INTERVAL 4 DAY),
    'ORDERED', 22400.00, 'Low-stock inhaler and cough syrup replenishment',
    'admin', DATE_SUB(NOW(), INTERVAL 1 DAY), 'admin', DATE_SUB(NOW(), INTERVAL 2 DAY)
FROM suppliers s
WHERE s.supplier_code = 'SUP-103'
  AND NOT EXISTS (SELECT 1 FROM purchase_orders WHERE po_number = 'PO-2026-103');

INSERT INTO purchase_orders (
    po_number, supplier_id, order_date, expected_date, status, total_amount,
    notes, approved_by, approved_at, created_by, created_at
)
SELECT
    'PO-2026-104', s.supplier_id, CURDATE(), DATE_ADD(CURDATE(), INTERVAL 7 DAY),
    'PENDING', 2900.00, 'Draft order awaiting pharmacist/admin approval',
    NULL, NULL, 'nimali', NOW()
FROM suppliers s
WHERE s.supplier_code = 'SUP-104'
  AND NOT EXISTS (SELECT 1 FROM purchase_orders WHERE po_number = 'PO-2026-104');

INSERT INTO purchase_orders (
    po_number, supplier_id, order_date, expected_date, status, total_amount,
    notes, approved_by, approved_at, created_by, created_at
)
SELECT
    'PO-2026-105', s.supplier_id, DATE_SUB(CURDATE(), INTERVAL 14 DAY), DATE_SUB(CURDATE(), INTERVAL 7 DAY),
    'CANCELLED', 1800.00, 'Cancelled: supplier could not confirm batch expiry >= 1 year',
    NULL, NULL, 'admin', DATE_SUB(NOW(), INTERVAL 14 DAY)
FROM suppliers s
WHERE s.supplier_code = 'SUP-105'
  AND NOT EXISTS (SELECT 1 FROM purchase_orders WHERE po_number = 'PO-2026-105');

-- Sample Purchase Order Items
-- PO-2026-101 (RECEIVED)
INSERT INTO purchase_order_items (po_id, medicine_id, medicine_code, medicine_name, ordered_qty, received_qty, unit_cost, line_total)
SELECT po.po_id, m.medicine_id, m.medicine_code, CONCAT(m.name, ' (', m.strength, ')'), 150, 150, 8.50, 1275.00
FROM purchase_orders po
JOIN medicines m ON m.medicine_code = 'MED-101'
WHERE po.po_number = 'PO-2026-101'
  AND NOT EXISTS (SELECT 1 FROM purchase_order_items pi WHERE pi.po_id = po.po_id AND pi.medicine_id = m.medicine_id);

INSERT INTO purchase_order_items (po_id, medicine_id, medicine_code, medicine_name, ordered_qty, received_qty, unit_cost, line_total)
SELECT po.po_id, m.medicine_id, m.medicine_code, CONCAT(m.name, ' (', m.strength, ')'), 100, 100, 12.75, 1275.00
FROM purchase_orders po
JOIN medicines m ON m.medicine_code = 'MED-103'
WHERE po.po_number = 'PO-2026-101'
  AND NOT EXISTS (SELECT 1 FROM purchase_order_items pi WHERE pi.po_id = po.po_id AND pi.medicine_id = m.medicine_id);

-- PO-2026-102 (PARTIAL: 50 of 100 Amoxicillin received, 0 of 80 Omeprazole received)
INSERT INTO purchase_order_items (po_id, medicine_id, medicine_code, medicine_name, ordered_qty, received_qty, unit_cost, line_total)
SELECT po.po_id, m.medicine_id, m.medicine_code, CONCAT(m.name, ' (', m.strength, ')'), 100, 50, 20.00, 2000.00
FROM purchase_orders po
JOIN medicines m ON m.medicine_code = 'MED-102'
WHERE po.po_number = 'PO-2026-102'
  AND NOT EXISTS (SELECT 1 FROM purchase_order_items pi WHERE pi.po_id = po.po_id AND pi.medicine_id = m.medicine_id);

INSERT INTO purchase_order_items (po_id, medicine_id, medicine_code, medicine_name, ordered_qty, received_qty, unit_cost, line_total)
SELECT po.po_id, m.medicine_id, m.medicine_code, CONCAT(m.name, ' (', m.strength, ')'), 80, 0, 27.50, 2200.00
FROM purchase_orders po
JOIN medicines m ON m.medicine_code = 'MED-107'
WHERE po.po_number = 'PO-2026-102'
  AND NOT EXISTS (SELECT 1 FROM purchase_order_items pi WHERE pi.po_id = po.po_id AND pi.medicine_id = m.medicine_id);

-- PO-2026-103 (ORDERED: ready for full receipt)
INSERT INTO purchase_order_items (po_id, medicine_id, medicine_code, medicine_name, ordered_qty, received_qty, unit_cost, line_total)
SELECT po.po_id, m.medicine_id, m.medicine_code, CONCAT(m.name, ' (', m.strength, ')'), 20, 0, 720.00, 14400.00
FROM purchase_orders po
JOIN medicines m ON m.medicine_code = 'MED-105'
WHERE po.po_number = 'PO-2026-103'
  AND NOT EXISTS (SELECT 1 FROM purchase_order_items pi WHERE pi.po_id = po.po_id AND pi.medicine_id = m.medicine_id);

INSERT INTO purchase_order_items (po_id, medicine_id, medicine_code, medicine_name, ordered_qty, received_qty, unit_cost, line_total)
SELECT po.po_id, m.medicine_id, m.medicine_code, CONCAT(m.name, ' (', m.strength, ')'), 25, 0, 320.00, 8000.00
FROM purchase_orders po
JOIN medicines m ON m.medicine_code = 'MED-106'
WHERE po.po_number = 'PO-2026-103'
  AND NOT EXISTS (SELECT 1 FROM purchase_order_items pi WHERE pi.po_id = po.po_id AND pi.medicine_id = m.medicine_id);

-- PO-2026-104 (PENDING)
INSERT INTO purchase_order_items (po_id, medicine_id, medicine_code, medicine_name, ordered_qty, received_qty, unit_cost, line_total)
SELECT po.po_id, m.medicine_id, m.medicine_code, CONCAT(m.name, ' (', m.strength, ')'), 100, 0, 15.00, 1500.00
FROM purchase_orders po
JOIN medicines m ON m.medicine_code = 'MED-104'
WHERE po.po_number = 'PO-2026-104'
  AND NOT EXISTS (SELECT 1 FROM purchase_order_items pi WHERE pi.po_id = po.po_id AND pi.medicine_id = m.medicine_id);

INSERT INTO purchase_order_items (po_id, medicine_id, medicine_code, medicine_name, ordered_qty, received_qty, unit_cost, line_total)
SELECT po.po_id, m.medicine_id, m.medicine_code, CONCAT(m.name, ' (', m.strength, ')'), 80, 0, 17.50, 1400.00
FROM purchase_orders po
JOIN medicines m ON m.medicine_code = 'MED-108'
WHERE po.po_number = 'PO-2026-104'
  AND NOT EXISTS (SELECT 1 FROM purchase_order_items pi WHERE pi.po_id = po.po_id AND pi.medicine_id = m.medicine_id);

-- PO-2026-105 (CANCELLED)
INSERT INTO purchase_order_items (po_id, medicine_id, medicine_code, medicine_name, ordered_qty, received_qty, unit_cost, line_total)
SELECT po.po_id, m.medicine_id, m.medicine_code, CONCAT(m.name, ' (', m.strength, ')'), 100, 0, 18.00, 1800.00
FROM purchase_orders po
JOIN medicines m ON m.medicine_code = 'MED-108'
WHERE po.po_number = 'PO-2026-105'
  AND NOT EXISTS (SELECT 1 FROM purchase_order_items pi WHERE pi.po_id = po.po_id AND pi.medicine_id = m.medicine_id);

-- Sample Stock Receipts (GRNs)
INSERT INTO stock_receipts (
    receipt_no, po_id, supplier_id, received_date, supplier_invoice_no, total_value, notes, received_by, created_at
)
SELECT
    'GRN-2026-101', po.po_id, po.supplier_id, DATE_SUB(CURDATE(), INTERVAL 12 DAY),
    'SPC-INV-8821', 2550.00, 'Delivered in good condition; all seals intact', 'nimali', DATE_SUB(NOW(), INTERVAL 12 DAY)
FROM purchase_orders po
WHERE po.po_number = 'PO-2026-101'
  AND NOT EXISTS (SELECT 1 FROM stock_receipts WHERE receipt_no = 'GRN-2026-101');

INSERT INTO stock_receipts (
    receipt_no, po_id, supplier_id, received_date, supplier_invoice_no, total_value, notes, received_by, created_at
)
SELECT
    'GRN-2026-102', po.po_id, po.supplier_id, DATE_SUB(CURDATE(), INTERVAL 2 DAY),
    'HEM-INV-4409', 1000.00, 'First partial delivery; remaining items backordered', 'admin', DATE_SUB(NOW(), INTERVAL 2 DAY)
FROM purchase_orders po
WHERE po.po_number = 'PO-2026-102'
  AND NOT EXISTS (SELECT 1 FROM stock_receipts WHERE receipt_no = 'GRN-2026-102');

-- Sample Stock Receipt Items
INSERT INTO stock_receipt_items (
    receipt_id, po_item_id, medicine_id, medicine_name, batch_id, batch_no, expiry_date, received_qty, unit_cost, line_total
)
SELECT
    sr.receipt_id, pi.po_item_id, pi.medicine_id, pi.medicine_name,
    b.batch_id, 'PCM-2026-A', DATE_ADD(CURDATE(), INTERVAL 365 DAY), 150, 8.50, 1275.00
FROM stock_receipts sr
JOIN purchase_orders po ON sr.po_id = po.po_id
JOIN purchase_order_items pi ON pi.po_id = po.po_id AND pi.medicine_code = 'MED-101'
LEFT JOIN medicine_batches b ON b.medicine_id = pi.medicine_id AND b.batch_no = 'PCM-2026-A'
WHERE sr.receipt_no = 'GRN-2026-101'
  AND NOT EXISTS (SELECT 1 FROM stock_receipt_items sri WHERE sri.receipt_id = sr.receipt_id AND sri.medicine_id = pi.medicine_id);

INSERT INTO stock_receipt_items (
    receipt_id, po_item_id, medicine_id, medicine_name, batch_id, batch_no, expiry_date, received_qty, unit_cost, line_total
)
SELECT
    sr.receipt_id, pi.po_item_id, pi.medicine_id, pi.medicine_name,
    b.batch_id, 'CET-2026-A', DATE_ADD(CURDATE(), INTERVAL 240 DAY), 100, 12.75, 1275.00
FROM stock_receipts sr
JOIN purchase_orders po ON sr.po_id = po.po_id
JOIN purchase_order_items pi ON pi.po_id = po.po_id AND pi.medicine_code = 'MED-103'
LEFT JOIN medicine_batches b ON b.medicine_id = pi.medicine_id AND b.batch_no = 'CET-2026-A'
WHERE sr.receipt_no = 'GRN-2026-101'
  AND NOT EXISTS (SELECT 1 FROM stock_receipt_items sri WHERE sri.receipt_id = sr.receipt_id AND sri.medicine_id = pi.medicine_id);

INSERT INTO stock_receipt_items (
    receipt_id, po_item_id, medicine_id, medicine_name, batch_id, batch_no, expiry_date, received_qty, unit_cost, line_total
)
SELECT
    sr.receipt_id, pi.po_item_id, pi.medicine_id, pi.medicine_name,
    b.batch_id, 'AMX-2026-B', DATE_ADD(CURDATE(), INTERVAL 18 DAY), 50, 20.00, 1000.00
FROM stock_receipts sr
JOIN purchase_orders po ON sr.po_id = po.po_id
JOIN purchase_order_items pi ON pi.po_id = po.po_id AND pi.medicine_code = 'MED-102'
LEFT JOIN medicine_batches b ON b.medicine_id = pi.medicine_id AND b.batch_no = 'AMX-2026-B'
WHERE sr.receipt_no = 'GRN-2026-102'
  AND NOT EXISTS (SELECT 1 FROM stock_receipt_items sri WHERE sri.receipt_id = sr.receipt_id AND sri.medicine_id = pi.medicine_id);
