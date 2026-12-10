# Pharmacy Management System - User Management & Authentication (Member 1)

This part of the project handles user login, user management (adding, viewing, editing, activating/deactivating, deleting, and searching/filtering users), roles, and role-based access control. It is built with standard Java, Swing, and MySQL using JDBC.

## Database Setup (XAMPP)

1. Open XAMPP and start both Apache and MySQL.
2. Go to http://localhost/phpmyadmin in your browser.
3. Use the Import tab (or paste into the SQL tab) to run `database/pharmacy_users.sql`.
4. The connection uses the default XAMPP credentials (`root` with no password). If your local MySQL setup is different, change the username and password in `src/pharmacy/db/Database.java`.

## Test Accounts

| Role | Username | Password | Access |
| --- | --- | --- | --- |
| ADMIN | `admin` | `admin123` | All modules, User Management, Activity Log |
| PHARMACIST | `nimali` | `pharma123` | Medicines, Prescriptions, Suppliers |
| CASHIER | `kasun` | `cashier123` | Billing & Sales, Medicines |

## How to Run in NetBeans

1. Create a new Java Application in NetBeans.
2. Copy the `src/pharmacy` folder into your project's `src` directory.
3. Download MySQL Connector/J (`mysql-connector-j-x.x.x.jar`) and add the JAR via Project Properties -> Libraries -> Classpath.
4. Run `pharmacy.Main`.

## Connecting Teammates' Screens

Right now, buttons for other modules (Medicines, Billing, Suppliers, etc.) in `DashboardWindow.java` just open temporary placeholders. When a teammate finishes their Swing window:

1. Open `DashboardWindow.java` and replace the placeholder code with their new window (for example, `new MedicineWindow().setVisible(true);`).
2. Keep the permission check line right before it so unauthorized roles cannot open it:

```java
Session.requireAccess(RoleAccess.MEDICINES); // blocks users who don't have access
```

## Java Concepts Used

- **Encapsulation:** Fields in `User` are kept private and accessed through getters and setters.
- **Inheritance:** `AdminUser`, `PharmacistUser`, and `CashierUser` all inherit from `User`.
- **Abstraction:** `User` is an abstract class, and role permissions are defined through the `AccessControl` interface.
- **Polymorphism:**
  - Method overriding: each role subclass implements its own `getAllowedFeatures()` and `getRoleSummary()`.
  - Method overloading: `UserManager.findUsers(keyword)` and `UserManager.findUsers(keyword, role, status)`, along with multiple `User` constructors.
- **Collections & Generics:** `ArrayList<User>` in `UserManager`, `HashMap<String, List<String>>` in `RoleAccess`, and `HashMap<String, Integer>` in `UserManager.countUsersByRole()`.
- **Exception Handling:** `try-catch-finally` blocks are used in `UserManager`, `ActivityLog`, and `Database`.
- **Custom Exceptions:** `InvalidInputException`, `DuplicateUserException`, and `AccessDeniedException`.
- **File I/O, Strings, and Date/Time:** `ActivityLog` saves logs to `logs/activity_log.txt` with timestamps formatted via `LocalDateTime` and `DateTimeFormatter`. `InputCheck` handles string trimming and validation.