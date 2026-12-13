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
