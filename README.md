# Pharmacy Management System — Member 1 (User Management & Authentication)

Handles **Login**, **User Management (Add, View, Update, Activate/Deactivate, Delete, Search & Filter)**, **Roles**, and **Access Control** using standard Java, Java Swing, and MySQL JDBC.

## 1. Database Setup (XAMPP / MySQL)
1. Start **Apache** and **MySQL** in XAMPP.
2. Open `http://localhost/phpmyadmin`.
3. Click **Import** (or open the **SQL** tab) and run `database/pharmacy_users.sql`.
4. If your MySQL user/password differs from XAMPP defaults (`root` / empty password), update `src/pharmacy/db/Database.java`.

## 2. Sample Login Accounts
| Role | Username | Password | Allowed Modules |
| :--- | :--- | :--- | :--- |
| **ADMIN** | `admin` | `admin123` | All modules + User Management + Activity Log |
| **PHARMACIST** | `nimali` | `pharma123` | Medicines, Prescriptions, Suppliers |
| **CASHIER** | `kasun` | `cashier123` | Billing & Sales, Medicines |

## 3. Running in NetBeans
1. Create a new **Java Application** in NetBeans and copy the `src/pharmacy` folder into the project's `src` folder.
2. Download **MySQL Connector/J** (`mysql-connector-j-x.x.x.jar`) and add it under **Project Properties -> Libraries -> Classpath**.
3. Run `pharmacy.Main`.

## 4. Connecting Teammates' Modules
Any group member can protect their module screen with one line:
```java
Session.requireAccess(RoleAccess.MEDICINES); // throws AccessDeniedException if not allowed
```
Then replace the placeholder call in `DashboardWindow.java` with their Swing window.

## 5. Core Java Concepts Covered (for Report & Presentation)
- **Encapsulation:** Private fields with getters/setters in `User`.
- **Inheritance:** `AdminUser`, `PharmacistUser`, and `CashierUser` extend `User`.
- **Abstraction:** `abstract class User` + `AccessControl` interface.
- **Polymorphism:**
  - *Method overriding:* `getAllowedFeatures()` and `getRoleSummary()` in each role subclass.
  - *Method overloading:* `UserManager.findUsers(keyword)` and `UserManager.findUsers(keyword, role, status)` plus overloaded `User` constructors.
- **Collections & Generics:** `ArrayList<User>` in `UserManager`, `HashMap<String, List<String>>` in `RoleAccess`, `HashMap<String, Integer>` in `UserManager.countUsersByRole()`.
- **Exception Handling (`try-catch-finally`):** Used in `UserManager`, `ActivityLog`, and `Database`.
- **Custom Exceptions:** `InvalidInputException`, `DuplicateUserException`, `AccessDeniedException`.
- **File Handling, Strings & Date/Time:** `ActivityLog` writes `logs/activity_log.txt` using `LocalDateTime` + `DateTimeFormatter`; `InputCheck` validates and normalizes input strings.
