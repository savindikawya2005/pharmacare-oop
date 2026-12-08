CREATE DATABASE IF NOT EXISTS pharmacy_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE pharmacy_db;

-- 1. Users (Member 1 & Member 6)
CREATE TABLE IF NOT EXISTS users (
    id INT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(100) NOT NULL,
    phone VARCHAR(25) NOT NULL,
    email VARCHAR(100) NOT NULL UNIQUE,
    username VARCHAR(50) NOT NULL UNIQUE,
    password_hash CHAR(64) NOT NULL,
    role ENUM('ADMIN', 'PHARMACIST', 'CASHIER') NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 2. Suppliers (Member 3)
CREATE TABLE IF NOT EXISTS suppliers (
    id INT AUTO_INCREMENT PRIMARY KEY,
    company_name VARCHAR(120) NOT NULL UNIQUE,
    contact_person VARCHAR(100) NOT NULL,
    phone VARCHAR(25) NOT NULL,
    email VARCHAR(100) NOT NULL,
    address VARCHAR(255) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE
);

-- 3. Medicines Catalog (Member 2)
CREATE TABLE IF NOT EXISTS medicines (
    id INT AUTO_INCREMENT PRIMARY KEY,
    sku VARCHAR(30) NOT NULL UNIQUE,
    name VARCHAR(120) NOT NULL,
    category VARCHAR(60) NOT NULL,
    medicine_type ENUM('PRESCRIPTION', 'OTC') NOT NULL,
    unit_price DECIMAL(10, 2) NOT NULL,
    reorder_level INT NOT NULL DEFAULT 20,
    controlled_schedule VARCHAR(30) NULL,
    max_qty_per_sale INT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE
);

-- 4. Medicine Batches & Expiry Tracking (Member 2 & Member 3)
CREATE TABLE IF NOT EXISTS medicine_batches (
    id INT AUTO_INCREMENT PRIMARY KEY,
    medicine_id INT NOT NULL,
    supplier_id INT NULL,
    batch_number VARCHAR(50) NOT NULL,
    expiry_date DATE NOT NULL,
    quantity_in_stock INT NOT NULL DEFAULT 0,
    cost_price DECIMAL(10, 2) NOT NULL,
    received_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_med_batch (medicine_id, batch_number),
    FOREIGN KEY (medicine_id) REFERENCES medicines(id),
    FOREIGN KEY (supplier_id) REFERENCES suppliers(id)
);

-- 5. Restock Orders (Member 3)
CREATE TABLE IF NOT EXISTS restock_orders (
    id INT AUTO_INCREMENT PRIMARY KEY,
    po_number VARCHAR(30) NOT NULL UNIQUE,
    supplier_id INT NOT NULL,
    ordered_by INT NOT NULL,
    order_date DATE NOT NULL,
    status ENUM('ORDERED', 'RECEIVED', 'CANCELLED') NOT NULL DEFAULT 'ORDERED',
    total_cost DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    FOREIGN KEY (supplier_id) REFERENCES suppliers(id),
    FOREIGN KEY (ordered_by) REFERENCES users(id)
);

-- 6. Restock Order Items (Member 3)
CREATE TABLE IF NOT EXISTS restock_items (
    id INT AUTO_INCREMENT PRIMARY KEY,
    restock_order_id INT NOT NULL,
    medicine_id INT NOT NULL,
    quantity INT NOT NULL,
    unit_cost DECIMAL(10, 2) NOT NULL,
    batch_number VARCHAR(50) NULL,
    expiry_date DATE NULL,
    FOREIGN KEY (restock_order_id) REFERENCES restock_orders(id),
    FOREIGN KEY (medicine_id) REFERENCES medicines(id)
);

-- 7. Patients (Member 4)
CREATE TABLE IF NOT EXISTS patients (
    id INT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(100) NOT NULL,
    phone VARCHAR(25) NOT NULL,
    email VARCHAR(100) NULL,
    date_of_birth DATE NOT NULL,
    allergies VARCHAR(255) NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE
);

-- 8. Prescriptions (Member 4)
CREATE TABLE IF NOT EXISTS prescriptions (
    id INT AUTO_INCREMENT PRIMARY KEY,
    prescription_code VARCHAR(30) NOT NULL UNIQUE,
    patient_id INT NOT NULL,
    doctor_name VARCHAR(100) NOT NULL,
    issue_date DATE NOT NULL,
    valid_until DATE NOT NULL,
    status ENUM('PENDING', 'VERIFIED', 'DISPENSED', 'CANCELLED') NOT NULL DEFAULT 'PENDING',
    verified_by INT NULL,
    notes VARCHAR(255) NULL,
    FOREIGN KEY (patient_id) REFERENCES patients(id),
    FOREIGN KEY (verified_by) REFERENCES users(id)
);

-- 9. Prescription Items (Member 4)
CREATE TABLE IF NOT EXISTS prescription_items (
    id INT AUTO_INCREMENT PRIMARY KEY,
    prescription_id INT NOT NULL,
    medicine_id INT NOT NULL,
    dosage_instructions VARCHAR(150) NOT NULL,
    quantity INT NOT NULL,
    FOREIGN KEY (prescription_id) REFERENCES prescriptions(id),
    FOREIGN KEY (medicine_id) REFERENCES medicines(id)
);

-- 10. Sales / POS Transactions (Member 5)
CREATE TABLE IF NOT EXISTS sales (
    id INT AUTO_INCREMENT PRIMARY KEY,
    receipt_number VARCHAR(30) NOT NULL UNIQUE,
    cashier_id INT NOT NULL,
    prescription_id INT NULL,
    sale_date DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    subtotal DECIMAL(10, 2) NOT NULL,
    discount_amount DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    total_amount DECIMAL(10, 2) NOT NULL,
    payment_method ENUM('CASH', 'CARD', 'INSURANCE') NOT NULL,
    FOREIGN KEY (cashier_id) REFERENCES users(id),
    FOREIGN KEY (prescription_id) REFERENCES prescriptions(id)
);

-- 11. Sale Line Items (Member 5)
CREATE TABLE IF NOT EXISTS sale_items (
    id INT AUTO_INCREMENT PRIMARY KEY,
    sale_id INT NOT NULL,
    medicine_id INT NOT NULL,
    batch_id INT NOT NULL,
    quantity INT NOT NULL,
    unit_price DECIMAL(10, 2) NOT NULL,
    line_total DECIMAL(10, 2) NOT NULL,
    FOREIGN KEY (sale_id) REFERENCES sales(id),
    FOREIGN KEY (medicine_id) REFERENCES medicines(id),
    FOREIGN KEY (batch_id) REFERENCES medicine_batches(id)
);

-- 12. Audit Logs (Member 6)
CREATE TABLE IF NOT EXISTS audit_logs (
    id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NULL,
    action VARCHAR(60) NOT NULL,
    entity_name VARCHAR(60) NOT NULL,
    details VARCHAR(255) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id)
);

-- ==========================================
-- SAMPLE SEED DATA
-- Default passwords (SHA-256 hashed):
--   admin      / admin123
--   pharmacist / pharm123
--   cashier    / cash123
-- ==========================================

INSERT IGNORE INTO users (full_name, phone, email, username, password_hash, role, active) VALUES
('Alice Morgan', '0771001001', 'admin@pharmacare.local', 'admin',
 '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9', 'ADMIN', TRUE),
('Dr. Brian Patel', '0771001002', 'pharmacist@pharmacare.local', 'pharmacist',
 '47a0df34426c6c34a4ee69b75e8a5c31872cddc43df8fbe5d84a020ca5a3c623', 'PHARMACIST', TRUE),
('Clara Reyes', '0771001003', 'cashier@pharmacare.local', 'cashier',
 'c246650737293ddc18fc357393db78d1ecc9d1fd1af95469115e4a29f983359a', 'CASHIER', TRUE);

INSERT IGNORE INTO suppliers (company_name, contact_person, phone, email, address) VALUES
('MedLife Distributors', 'David Chen', '0112345678', 'orders@medlife.example', '45 Wellness Ave, Colombo'),
('HealthCore Pharma Supply', 'Sara Khan', '0112987654', 'sales@healthcore.example', '12 Harbor Rd, Kandy');

INSERT IGNORE INTO medicines (sku, name, category, medicine_type, unit_price, reorder_level, controlled_schedule, max_qty_per_sale) VALUES
('MED-1001', 'Amoxicillin 500mg', 'Antibiotic', 'PRESCRIPTION', 12.50, 25, 'Schedule-II', NULL),
('MED-1002', 'Paracetamol 500mg', 'Analgesic', 'OTC', 3.00, 50, NULL, 5),
('MED-1003', 'Ibuprofen 400mg', 'Anti-inflammatory', 'OTC', 4.75, 40, NULL, 3),
('MED-1004', 'Metformin 850mg', 'Antidiabetic', 'PRESCRIPTION', 15.00, 30, 'Schedule-III', NULL);

INSERT IGNORE INTO medicine_batches (medicine_id, supplier_id, batch_number, expiry_date, quantity_in_stock, cost_price) VALUES
(1, 1, 'AMX-2026A', DATE_ADD(CURDATE(), INTERVAL 180 DAY), 60, 8.00),
(2, 1, 'PCM-2026B', DATE_ADD(CURDATE(), INTERVAL 20 DAY), 15, 1.50),
(3, 2, 'IBU-2027A', DATE_ADD(CURDATE(), INTERVAL 365 DAY), 80, 2.50),
(4, 2, 'MET-2026C', DATE_ADD(CURDATE(), INTERVAL 120 DAY), 45, 9.50);

INSERT IGNORE INTO patients (full_name, phone, email, date_of_birth, allergies) VALUES
('Daniel Silva', '0712223344', 'daniel@example.com', '1990-05-14', 'Penicillin'),
('Emma Fernando', '0715556677', 'emma@example.com', '1984-11-02', 'None');