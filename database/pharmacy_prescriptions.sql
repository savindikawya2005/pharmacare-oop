-- Pharmacy Management System - Customer & Prescription Management (Member 4)
-- Run this script in phpMyAdmin (XAMPP) or MySQL Workbench AFTER pharmacy_users.sql and pharmacy_inventory.sql

CREATE DATABASE IF NOT EXISTS pharmacy_user;
USE pharmacy_user;

-- Table 1: Customer profiles
CREATE TABLE IF NOT EXISTS customers (
    customer_id INT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(100) NOT NULL,
    phone VARCHAR(20) NOT NULL UNIQUE,
    nic VARCHAR(20) NOT NULL UNIQUE,
    email VARCHAR(100) NULL,
    date_of_birth DATE NULL,
    address VARCHAR(200) NULL,
    allergies VARCHAR(255) NULL,
    notes VARCHAR(255) NULL,
    active TINYINT(1) NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Table 2: Prescriptions linked to customers
CREATE TABLE IF NOT EXISTS prescriptions (
    prescription_id INT AUTO_INCREMENT PRIMARY KEY,
    prescription_no VARCHAR(30) NOT NULL UNIQUE,
    customer_id INT NOT NULL,
    doctor_name VARCHAR(100) NOT NULL,
    doctor_license VARCHAR(50) NULL,
    prescription_type ENUM('REGULAR', 'CONTROLLED') NOT NULL DEFAULT 'REGULAR',
    issue_date DATE NOT NULL,
    expiry_date DATE NOT NULL,
    diagnosis VARCHAR(200) NULL,
    status ENUM('PENDING', 'VERIFIED', 'DISPENSED', 'REJECTED') NOT NULL DEFAULT 'PENDING',
    verified_by VARCHAR(50) NULL,
    verified_at DATETIME NULL,
    verification_notes VARCHAR(255) NULL,
    created_by VARCHAR(50) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_rx_customer FOREIGN KEY (customer_id)
        REFERENCES customers(customer_id)
        ON DELETE RESTRICT
        ON UPDATE CASCADE
);

-- Table 3: Medicines included in each prescription
CREATE TABLE IF NOT EXISTS prescription_items (
    item_id INT AUTO_INCREMENT PRIMARY KEY,
    prescription_id INT NOT NULL,
    medicine_id INT NOT NULL,
    medicine_name VARCHAR(150) NOT NULL,
    dosage VARCHAR(120) NOT NULL,
    duration_days INT NOT NULL DEFAULT 5,
    quantity INT NOT NULL,
    CONSTRAINT fk_rx_item_prescription FOREIGN KEY (prescription_id)
        REFERENCES prescriptions(prescription_id)
        ON DELETE CASCADE
        ON UPDATE CASCADE,
    CONSTRAINT fk_rx_item_medicine FOREIGN KEY (medicine_id)
        REFERENCES medicines(medicine_id)
        ON DELETE RESTRICT
        ON UPDATE CASCADE
);

-- Sample customers (safe to re-run)
INSERT INTO customers (full_name, phone, nic, email, date_of_birth, address, allergies, notes, active)
VALUES
    ('Sanduni Fernando', '0719876543', '196545612345', 'sanduni.f@gmail.com', '1965-04-12',
     '45 Galle Road, Colombo 03', 'Penicillin', 'Asthma patient, senior citizen', 1),
    ('Kamal Jayawardena', '0771234567', '198812345678', 'kamal.j@gmail.com', '1988-09-20',
     '12 Kandy Road, Kelaniya', 'None', 'Regular walk-in customer', 1),
    ('Ruwan Bandara', '0764567890', '199223456789', 'ruwan.b@gmail.com', '1992-01-15',
     '78 Peradeniya Road, Kandy', 'Aspirin', 'Prefers evening pickup', 1),
    ('Dilini Perera', '0775551122', '197934567890', 'dilini.p@yahoo.com', '1979-11-03',
     '23 High Level Road, Nugegoda', 'Sulfa drugs', 'Type 2 diabetes - monthly refills', 1),
    ('Nuwan Silva', '0703334455', '200156789012', 'nuwan.s@gmail.com', '2001-06-28',
     '9 Station Road, Gampaha', 'None', 'Inactive test customer', 0)
ON DUPLICATE KEY UPDATE full_name = VALUES(full_name);

-- Sample prescriptions (includes PENDING, VERIFIED, DISPENSED, REJECTED, and an expired PENDING one for testing)
INSERT INTO prescriptions (
    prescription_no, customer_id, doctor_name, doctor_license, prescription_type,
    issue_date, expiry_date, diagnosis, status, verified_by, verified_at, verification_notes, created_by
)
SELECT
    'RX-2026-104', c.customer_id, 'Dr. Anura Wijesinghe', 'SLMC-24510', 'REGULAR',
    DATE_SUB(CURDATE(), INTERVAL 3 DAY), DATE_ADD(CURDATE(), INTERVAL 27 DAY),
    'Mild asthma flare-up and respiratory infection', 'DISPENSED', 'nimali',
    DATE_SUB(NOW(), INTERVAL 1 DAY), 'Checked penicillin allergy; dispensed safely', 'nimali'
FROM customers c
WHERE c.phone = '0719876543'
  AND NOT EXISTS (SELECT 1 FROM prescriptions WHERE prescription_no = 'RX-2026-104');

INSERT INTO prescriptions (
    prescription_no, customer_id, doctor_name, doctor_license, prescription_type,
    issue_date, expiry_date, diagnosis, status, verified_by, verified_at, verification_notes, created_by
)
SELECT
    'RX-2026-105', c.customer_id, 'Dr. Chaminda Rathnayake', 'SLMC-31088', 'REGULAR',
    CURDATE(), DATE_ADD(CURDATE(), INTERVAL 30 DAY),
    'Blood sugar management - monthly refill', 'PENDING', NULL, NULL, NULL, 'nimali'
FROM customers c
WHERE c.phone = '0775551122'
  AND NOT EXISTS (SELECT 1 FROM prescriptions WHERE prescription_no = 'RX-2026-105');

INSERT INTO prescriptions (
    prescription_no, customer_id, doctor_name, doctor_license, prescription_type,
    issue_date, expiry_date, diagnosis, status, verified_by, verified_at, verification_notes, created_by
)
SELECT
    'RX-2026-106', c.customer_id, 'Dr. Malini Gunasekara', 'SLMC-19872', 'CONTROLLED',
    DATE_SUB(CURDATE(), INTERVAL 1 DAY), DATE_ADD(CURDATE(), INTERVAL 14 DAY),
    'Severe acid reflux and gastric ulcer treatment', 'VERIFIED', 'nimali',
    NOW(), 'Doctor SLMC license verified; no drug allergies', 'admin'
FROM customers c
WHERE c.phone = '0771234567'
  AND NOT EXISTS (SELECT 1 FROM prescriptions WHERE prescription_no = 'RX-2026-106');

INSERT INTO prescriptions (
    prescription_no, customer_id, doctor_name, doctor_license, prescription_type,
    issue_date, expiry_date, diagnosis, status, verified_by, verified_at, verification_notes, created_by
)
SELECT
    'RX-2026-107', c.customer_id, 'Dr. Sunil Jayasooriya', 'SLMC-27401', 'CONTROLLED',
    DATE_SUB(CURDATE(), INTERVAL 40 DAY), DATE_SUB(CURDATE(), INTERVAL 10 DAY),
    'Expired prescription for testing verification block', 'PENDING', NULL, NULL, NULL, 'admin'
FROM customers c
WHERE c.phone = '0764567890'
  AND NOT EXISTS (SELECT 1 FROM prescriptions WHERE prescription_no = 'RX-2026-107');

INSERT INTO prescriptions (
    prescription_no, customer_id, doctor_name, doctor_license, prescription_type,
    issue_date, expiry_date, diagnosis, status, verified_by, verified_at, verification_notes, created_by
)
SELECT
    'RX-2026-108', c.customer_id, 'Dr. Anura Wijesinghe', 'SLMC-24510', 'REGULAR',
    DATE_SUB(CURDATE(), INTERVAL 5 DAY), DATE_ADD(CURDATE(), INTERVAL 25 DAY),
    'Bacterial throat infection', 'REJECTED', 'nimali',
    DATE_SUB(NOW(), INTERVAL 4 DAY), 'Rejected: Patient is allergic to Penicillin family (Amoxicillin)', 'nimali'
FROM customers c
WHERE c.phone = '0719876543'
  AND NOT EXISTS (SELECT 1 FROM prescriptions WHERE prescription_no = 'RX-2026-108');

-- Sample prescription items
INSERT INTO prescription_items (prescription_id, medicine_id, medicine_name, dosage, duration_days, quantity)
SELECT p.prescription_id, m.medicine_id, CONCAT(m.name, ' (', m.strength, ')'),
       '2 puffs when needed for wheezing', 30, 1
FROM prescriptions p
JOIN medicines m ON m.medicine_code = 'MED-105'
WHERE p.prescription_no = 'RX-2026-104'
  AND NOT EXISTS (
      SELECT 1 FROM prescription_items pi
      WHERE pi.prescription_id = p.prescription_id AND pi.medicine_id = m.medicine_id
  );

INSERT INTO prescription_items (prescription_id, medicine_id, medicine_name, dosage, duration_days, quantity)
SELECT p.prescription_id, m.medicine_id, CONCAT(m.name, ' (', m.strength, ')'),
       '1 tablet twice daily after meals', 30, 60
FROM prescriptions p
JOIN medicines m ON m.medicine_code = 'MED-104'
WHERE p.prescription_no = 'RX-2026-105'
  AND NOT EXISTS (
      SELECT 1 FROM prescription_items pi
      WHERE pi.prescription_id = p.prescription_id AND pi.medicine_id = m.medicine_id
  );

INSERT INTO prescription_items (prescription_id, medicine_id, medicine_name, dosage, duration_days, quantity)
SELECT p.prescription_id, m.medicine_id, CONCAT(m.name, ' (', m.strength, ')'),
       '1 capsule daily before breakfast', 14, 14
FROM prescriptions p
JOIN medicines m ON m.medicine_code = 'MED-107'
WHERE p.prescription_no = 'RX-2026-106'
  AND NOT EXISTS (
      SELECT 1 FROM prescription_items pi
      WHERE pi.prescription_id = p.prescription_id AND pi.medicine_id = m.medicine_id
  );

INSERT INTO prescription_items (prescription_id, medicine_id, medicine_name, dosage, duration_days, quantity)
SELECT p.prescription_id, m.medicine_id, CONCAT(m.name, ' (', m.strength, ')'),
       '1 capsule three times daily', 5, 15
FROM prescriptions p
JOIN medicines m ON m.medicine_code = 'MED-102'
WHERE p.prescription_no = 'RX-2026-107'
  AND NOT EXISTS (
      SELECT 1 FROM prescription_items pi
      WHERE pi.prescription_id = p.prescription_id AND pi.medicine_id = m.medicine_id
  );

INSERT INTO prescription_items (prescription_id, medicine_id, medicine_name, dosage, duration_days, quantity)
SELECT p.prescription_id, m.medicine_id, CONCAT(m.name, ' (', m.strength, ')'),
       '1 capsule every 8 hours', 7, 21
FROM prescriptions p
JOIN medicines m ON m.medicine_code = 'MED-102'
WHERE p.prescription_no = 'RX-2026-108'
  AND NOT EXISTS (
      SELECT 1 FROM prescription_items pi
      WHERE pi.prescription_id = p.prescription_id AND pi.medicine_id = m.medicine_id
  );
