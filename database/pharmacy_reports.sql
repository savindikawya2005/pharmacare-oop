-- Pharmacy Management System - Reports & Dashboard (Member 6)
-- Run this script in phpMyAdmin (XAMPP) or MySQL Workbench AFTER the other module SQL scripts.

CREATE DATABASE IF NOT EXISTS pharmacy_user;
USE pharmacy_user;

-- Saved report presets / configurations that staff can create, edit, deactivate, delete, and re-run
CREATE TABLE IF NOT EXISTS saved_reports (
    report_id INT AUTO_INCREMENT PRIMARY KEY,
    report_code VARCHAR(30) NOT NULL UNIQUE,
    title VARCHAR(120) NOT NULL,
    report_type ENUM('SALES', 'INVENTORY', 'PURCHASE') NOT NULL,
    date_from DATE NULL,
    date_to DATE NULL,
    filter_summary VARCHAR(200) NULL,
    notes VARCHAR(255) NULL,
    created_by VARCHAR(50) NOT NULL,
    active TINYINT(1) NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_run_at DATETIME NULL
);

-- Sample report presets (safe to re-run)
INSERT INTO saved_reports (
    report_code, title, report_type, date_from, date_to, filter_summary, notes, created_by, active, last_run_at
)
VALUES
    ('RPT-SLS-001', 'Monthly Sales & Revenue Summary', 'SALES',
     DATE_SUB(CURDATE(), INTERVAL 30 DAY), CURDATE(),
     'STATUS=ALL;PAYMENT=ALL',
     'Tracks paid, partial, and voided invoices over the last 30 days', 'admin', 1, NOW()),
    ('RPT-SLS-002', 'Outstanding / Partial Invoices Review', 'SALES',
     DATE_SUB(CURDATE(), INTERVAL 60 DAY), CURDATE(),
     'STATUS=PARTIAL;PAYMENT=ALL',
     'Follow-up list for counter invoices with unpaid balances', 'admin', 1, NULL),
    ('RPT-INV-001', 'Low Stock & Reorder Valuation', 'INVENTORY',
     NULL, NULL,
     'CATEGORY=ALL;HEALTH=LOW_STOCK;DAYS=30',
     'Highlights medicines below reorder level for purchasing', 'admin', 1, NOW()),
    ('RPT-INV-002', 'Near-Expiry & Expired Batch Audit', 'INVENTORY',
     NULL, NULL,
     'CATEGORY=ALL;HEALTH=EXPIRING_SOON;DAYS=30',
     'Batches expiring within 30 days for FEFO clearance', 'admin', 1, NULL),
    ('RPT-PUR-001', 'Supplier Spend & Open PO Status', 'PURCHASE',
     DATE_SUB(CURDATE(), INTERVAL 30 DAY), CURDATE(),
     'STATUS=ALL;SUPPLIER=0',
     'Reviews supplier order totals, receipts, and overdue deliveries', 'admin', 1, NOW()),
    ('RPT-PUR-002', 'Cancelled Orders Archive', 'PURCHASE',
     DATE_SUB(CURDATE(), INTERVAL 90 DAY), CURDATE(),
     'STATUS=CANCELLED;SUPPLIER=0',
     'Inactive audit preset kept for reference', 'admin', 0, NULL)
ON DUPLICATE KEY UPDATE title = VALUES(title);
