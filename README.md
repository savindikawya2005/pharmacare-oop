# Pharmacy Management System - User Management & Authentication (Member 1)

This module handles user login, user management (adding, viewing, editing, activating/deactivating, deleting, and searching/filtering staff accounts), user roles, and role-based access control. It is built with standard Java, Java Swing, and MySQL using JDBC.

## Database Setup (XAMPP)

1. Open XAMPP and start **Apache** and **MySQL**.
2. Go to http://localhost/phpmyadmin in your browser.
3. Use the **Import** tab (or paste into the **SQL** tab) to run `database/pharmacy_users.sql`. This creates the `pharmacy_user` database and `users` table with starter accounts.
4. The connection uses default XAMPP credentials (`root` with an empty password). If your local MySQL setup is different, update `USER` and `PASSWORD` in `src/pharmacy/db/Database.java`.

## How to Run

1. Make sure the MySQL JDBC driver (`mysql-connector-j-*.jar`) is placed inside the `lib/` folder.
2. Run the project in either way:
   - **Windows (quickest):** Open a terminal in the project folder and run `.\run.bat`
   - **In Java IDE:** Add the `.jar` inside `lib/` to your project classpath / Referenced Libraries and run `src/pharmacy/Main.java`.

## Test Accounts

| Role | Username | Password | Access |
| --- | --- | --- | --- |
| ADMIN | `admin` | `admin123` | All modules, User Management, Activity Log |
| PHARMACIST | `nimali` | `pharma123` | Medicines, Prescriptions, Suppliers |
| CASHIER | `kasun` | `cashier123` | Billing & Sales, Medicines |

## Connecting Teammates' Screens

Right now, buttons for other modules (Medicines, Prescriptions, Billing, Suppliers, Reports) in `DashboardWindow.java` open temporary placeholders. When a teammate finishes their Swing window:

1. Open `src/pharmacy/ui/DashboardWindow.java` and replace the placeholder call with their window (for example, `new MedicineWindow().setVisible(true);`).
2. Keep the permission check in place so unauthorized roles cannot open it:

```java
Session.requireAccess(RoleAccess.MEDICINES); // blocks users who don't have access
```

## Java Concepts Used

- **Encapsulation:** Fields in `User` are private and accessed through getters and setters.
- **Inheritance:** `AdminUser`, `PharmacistUser`, and `CashierUser` inherit from `User`.
- **Abstraction:** `User` is an abstract class, and role permissions are defined through the `AccessControl` interface.
- **Polymorphism:**
  - Method overriding: each role subclass implements its own `getAllowedFeatures()` and `getRoleSummary()`.
  - Method overloading: `UserManager.findUsers(keyword)` and `UserManager.findUsers(keyword, role, status)`, along with overloaded `User` constructors.
- **Collections & Generics:** `ArrayList<User>` in `UserManager`, `HashMap<String, List<String>>` in `RoleAccess`, and `HashMap<String, Integer>` in `UserManager.countUsersByRole()`.
- **Exception Handling:** `try-catch-finally` blocks are used in `UserManager`, `ActivityLog`, and `Database`.
- **Custom Exceptions:** `InvalidInputException`, `DuplicateUserException`, and `AccessDeniedException`.
- **File I/O, Strings, and Date/Time:** `ActivityLog` saves logs to `logs/activity_log.txt` with timestamps formatted via `LocalDateTime` and `DateTimeFormatter`. `InputCheck` handles string validation and SHA-256 password hashing.

---

# Medicine & Inventory Management (Member 2)

This module handles medicine records, batch-level stock & expiry tracking, non-expired saleable stock calculation, controlled stock adjustments with an audit log, and low-stock / expiry alerts.

## Additional Database Setup

1. After importing `database/pharmacy_users.sql`, import `database/pharmacy_inventory.sql` in phpMyAdmin (or MySQL Workbench).
2. This creates `medicines`, `medicine_batches`, and `stock_adjustments` inside `pharmacy_user` along with sample medicines and batches.

## Member 2 Role Access

- **ADMIN & PHARMACIST:** Full access to add/edit/deactivate/delete medicines, add/update batches, apply controlled stock adjustments, and view/export alerts.
- **CASHIER:** View/search medicines, inspect batch quantities/expiry dates, and view alerts (editing and adjustments are blocked).

## Integration Hooks for Teammates

- **Member 3 (Sales & Billing):** Use `InventoryManager` (via `StockOperations`) inside your checkout transaction:
  - `getSaleableStock(medicineId)` / `getSaleableBatches(medicineId)` to check non-expired stock.
  - `deductBatchStock(conn, batchId, quantity)` or `deductStockFefo(conn, medicineId, quantity)` to atomically deduct stock and reject expired batches.
- **Member 5 (Supplier & Purchase):** Use `receiveBatchStock(conn, medicineId, batchNo, expiryDate, quantity)` when confirming goods receipt.

## Java Concepts Used (Member 2)

- **Encapsulation & Composition:** `Medicine` holds private metadata and its `ArrayList<MedicineBatch>` to compute `getSaleableStock()` and `getExpiredStock()`.
- **Abstraction:** `StockOperations` interface defines shared inventory operations; `StockAlert` is an abstract base class for alerts.
- **Inheritance & Polymorphism:**
  - Method overriding: `LowStockAlert` and `ExpiryAlert` extend `StockAlert` and override `getAlertType()`, `getSeverity()`, and `getDetails()`.
  - Method overloading: `InventoryManager.findMedicines(keyword)` and `InventoryManager.findMedicines(keyword, category, statusFilter)`.
- **Collections & Generics:** `ArrayList<Medicine>`, `ArrayList<MedicineBatch>`, `ArrayList<StockAlert>`, `HashMap<MedicineCategory, Integer>`, and `HashMap<Integer, Integer>`.
- **Exception Handling & Transactions:** `try-catch-finally` for JDBC/File I/O and `commit()`/`rollback()` in `adjustBatchStock()`.
- **Custom Exceptions:** `DuplicateMedicineException`, `InsufficientStockException`, and `ExpiredBatchException`.
- **Date/Time & File I/O:** `LocalDate` / `ChronoUnit.DAYS` for expiry tracking and `InventoryManager.exportAlertsToFile()` writing alert reports to `exports/`.

---

# Customer & Prescription Management (Member 4)

This module handles customer profiles (including drug allergy tracking), prescription entry with prescribed medicines, pharmacist verification workflow (verify, reject, mark dispensed with expiry and allergy safety checks), customer prescription history, and text file exports.

## Additional Database Setup

1. After importing `database/pharmacy_users.sql` and `database/pharmacy_inventory.sql`, import `database/pharmacy_prescriptions.sql` in phpMyAdmin (or MySQL Workbench).
2. This creates `customers`, `prescriptions`, and `prescription_items` inside `pharmacy_user` along with sample customers and prescriptions.

## Member 4 Role Access

- **ADMIN & PHARMACIST:** Full access to manage customer profiles, add prescriptions, verify/reject/dispense prescriptions, view history, and export reports.
- **CASHIER:** Access is blocked via `Session.requireAccess(RoleAccess.PRESCRIPTIONS)`.

## Java Concepts Used (Member 4)

- **Encapsulation:** Private fields with getters and setters in `Customer`, `Prescription`, and `PrescriptionItem`.
- **Inheritance:** `RegularPrescription` and `ControlledPrescription` inherit from `Prescription`.
- **Abstraction:** `Prescription` is an abstract class and `PrescriptionOperations` is an interface implemented by `PrescriptionManager`.
- **Polymorphism:**
  - Method overriding: `RegularPrescription` and `ControlledPrescription` override `getPrescriptionType()`, `getVerificationRule()`, and `isRefillAllowed()`.
  - Method overloading: `CustomerManager.findCustomers(keyword)` / `findCustomers(keyword, statusFilter)`, `PrescriptionManager.findPrescriptions(keyword)` / `findPrescriptions(keyword, statusFilter, typeFilter)`, and overloaded constructors.
- **Collections & Generics:** `ArrayList<Customer>`, `ArrayList<Prescription>`, `ArrayList<PrescriptionItem>`, and `HashMap<String, Integer>` for status summaries.
- **Exception Handling & Transactions:** `try-catch-finally` blocks for JDBC and File I/O, plus transaction `commit()`/`rollback()` in `PrescriptionManager.addPrescription()`.
- **Custom Exceptions:** `DuplicateCustomerException`, `DuplicatePrescriptionException`, and `InvalidPrescriptionStateException`.
- **Date/Time, Strings & File I/O:** `LocalDate`, `LocalDateTime`, `Period` (age calculation), regex/string validation in `PrescriptionCheck`, and `BufferedWriter` exporting prescription slips and customer history to `exports/`.

---

# Supplier & Purchase Management (Member 5)

This module handles pharmaceutical supplier profiles, purchase orders (creation, low-stock replenishment suggestions, approval, cancellation, deletion), and goods receipt (GRN) processing that atomically adds received medicine batches into inventory via `InventoryManager.receiveBatchStock`.

## Additional Database Setup

1. After importing `database/pharmacy_users.sql` and `database/pharmacy_inventory.sql`, import `database/pharmacy_suppliers.sql` in phpMyAdmin (or MySQL Workbench).
2. This creates `suppliers`, `purchase_orders`, `purchase_order_items`, `stock_receipts`, and `stock_receipt_items` inside `pharmacy_user` along with sample suppliers, purchase orders, and stock receipts.

## Member 5 Role Access

- **ADMIN & PHARMACIST:** Full access to manage suppliers, create/approve/cancel/delete purchase orders, record stock receipts, and export PO / GRN documents.
- **CASHIER:** Access is blocked via `Session.requireAccess(RoleAccess.SUPPLIERS)`.

## Java Concepts Used (Member 5)

- **Encapsulation:** Private fields with getters, setters, and computed totals in `Supplier`, `PurchaseOrder`, `PurchaseOrderItem`, `StockReceipt`, and `StockReceiptItem`.
- **Abstraction & Inheritance:** `PurchaseDocument` is an abstract parent class extended by `PurchaseOrder` and `StockReceipt`; `PurchaseOperations` is an interface implemented by `PurchaseManager`.
- **Polymorphism:**
  - Method overriding: `PurchaseOrder` and `StockReceipt` override `getDocumentType()`, `getStatusLabel()`, `getTotalUnits()`, and `getDocumentSummary()`.
  - Method overloading: `SupplierManager.findSuppliers(keyword)` / `findSuppliers(keyword, statusFilter, typeFilter)`, `PurchaseManager.findPurchaseOrders(keyword)` / `findPurchaseOrders(keyword, statusFilter, supplierId)`, and overloaded model constructors.
- **Collections & Generics:** `ArrayList<Supplier>`, `ArrayList<PurchaseOrder>`, `ArrayList<PurchaseOrderItem>`, `ArrayList<StockReceipt>`, `ArrayList<StockReceiptItem>`, and `HashMap` summaries (`countSuppliersByType()`, `countOrdersByStatus()`).
- **Exception Handling & Transactions:** `try-catch-finally` blocks for JDBC and File I/O, plus transaction `commit()`/`rollback()` in `createPurchaseOrder()` and `receiveStock()`.
- **Custom Exceptions:** `DuplicateSupplierException`, `DuplicatePurchaseOrderException`, and `InvalidPurchaseStateException`.
- **Date/Time, Strings & File I/O:** `LocalDate`, `LocalDateTime`, overdue order checks, input validation in `PurchaseCheck`, and `BufferedWriter` exporting PO slips and GRN notes to `exports/`.

---

# Reports & Dashboard (Member 6)

This module provides an Executive Dashboard with Java2D visual charts and operational alerts, detailed Sales & Billing, Inventory & Stock Valuation, and Supplier & Purchase reports, TXT/CSV file exports, and saved report presets (full CRUD with search, filter, and one-click re-run).

## Additional Database Setup

1. After importing the other module scripts (`pharmacy_users.sql`, `pharmacy_inventory.sql`, `pharmacy_sales.sql`, `pharmacy_prescriptions.sql`, `pharmacy_suppliers.sql`), import `database/pharmacy_reports.sql` in phpMyAdmin (or MySQL Workbench).
2. This creates the `saved_reports` table inside `pharmacy_user` along with sample report presets.

## Member 6 Role Access

- **ADMIN:** Full access to the Executive Dashboard, Sales/Inventory/Purchase reports, TXT/CSV exports, and Saved Report Presets (`RoleAccess.REPORTS`).
- **PHARMACIST & CASHIER:** Access is blocked via `Session.requireAccess(RoleAccess.REPORTS)`.

## Java Concepts Used (Member 6)

- **Encapsulation:** Private fields with getters and setters in `PharmacyReport`, `SalesReport`, `InventoryReport`, `PurchaseReport`, `DashboardStats`, `SavedReport`, and report row classes.
- **Abstraction & Inheritance:** `PharmacyReport` is an abstract base class extended by `SalesReport`, `InventoryReport`, and `PurchaseReport`; `ReportOperations` is an interface implemented by `ReportManager`.
- **Polymorphism:**
  - Method overriding: each report subclass overrides `getReportType()`, `getKeyMetricLabel()`, `getKeyMetricValue()`, `getColumnHeaders()`, `getTableRows()`, and `buildTextSummary()`.
  - Method overloading: `generateSalesReport(...)`, `generateInventoryReport(...)`, `generatePurchaseReport(...)`, `findSavedReports(...)`, and overloaded `PharmacyReport` / `SavedReport` constructors.
- **Collections & Generics:** `ArrayList` for report rows and saved presets, `HashMap` for payment/cashier/category/supplier breakdowns, and `LinkedHashMap` for time-series and category chart data.
- **Exception Handling & Custom Exceptions:** `try-catch-finally` blocks for JDBC and File I/O, plus `DuplicateReportException`, `ReportGenerationException`, `InvalidInputException`, and `AccessDeniedException`.
- **Date/Time, Strings & File I/O:** `LocalDate`, `LocalDateTime`, `ReportCheck` date/string/CSV validation, pure Swing `Graphics2D` charts in `ReportChartPanel`, and `BufferedWriter` exporting `.txt` and `.csv` reports to `exports/`.
