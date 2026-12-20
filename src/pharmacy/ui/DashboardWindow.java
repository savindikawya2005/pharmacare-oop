package pharmacy.ui;

import pharmacy.auth.ActivityLog;
import pharmacy.auth.RoleAccess;
import pharmacy.auth.Session;
import pharmacy.error.AccessDeniedException;
import pharmacy.model.User;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;

// Main menu shown after login. Only enables modules permitted for the user's role.
public class DashboardWindow extends JFrame {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private final User currentUser;

    public DashboardWindow(User currentUser) {
        this.currentUser = currentUser;

        setTitle("Pharmacy Management System - Dashboard (" + currentUser.getRole() + ")");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(700, 440);
        setLocationRelativeTo(null);

        buildLayout();
    }

    private void buildLayout() {
        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));

        // Top user bar
        JPanel topBar = new JPanel(new BorderLayout());
        topBar.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Color.LIGHT_GRAY));

        JPanel userInfo = new JPanel(new GridLayout(2, 1));
        JLabel welcomeLabel = new JLabel("Welcome, " + currentUser.getFullName() + " [" + currentUser.getRole() + "]");
        welcomeLabel.setFont(new Font("SansSerif", Font.BOLD, 16));
        welcomeLabel.setForeground(new Color(22, 90, 130));

        String loginTime = currentUser.getLastLogin() != null
                ? currentUser.getLastLogin().format(TIME_FORMAT)
                : "First login";
        JLabel roleLabel = new JLabel(currentUser.getRoleSummary() + "  |  Signed in: " + loginTime);
        roleLabel.setForeground(Color.DARK_GRAY);

        userInfo.add(welcomeLabel);
        userInfo.add(roleLabel);

        JButton logoutButton = new JButton("Sign Out");
        logoutButton.addActionListener(e -> signOut());

        JPanel topRight = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        topRight.add(logoutButton);

        topBar.add(userInfo, BorderLayout.CENTER);
        topBar.add(topRight, BorderLayout.EAST);

        // Center module grid (6 modules for the 6-member group project)
        JPanel moduleGrid = new JPanel(new GridLayout(2, 3, 14, 14));
        moduleGrid.setBorder(BorderFactory.createEmptyBorder(14, 0, 14, 0));

        moduleGrid.add(createModuleButton("User Management", RoleAccess.MANAGE_USERS, this::openUserWindow));
        moduleGrid.add(createModuleButton("Medicine Inventory", RoleAccess.MEDICINES, this::openMedicineWindow));
        moduleGrid.add(createModuleButton("Customers & Prescriptions", RoleAccess.PRESCRIPTIONS,
                this::openPrescriptionWindow));
        moduleGrid.add(createModuleButton("Billing & Sales", RoleAccess.BILLING,
                () -> showTeammateModule("Billing & Sales")));
        moduleGrid.add(createModuleButton("Suppliers", RoleAccess.SUPPLIERS,
                this::openSupplierWindow));
        moduleGrid.add(createModuleButton("Reports", RoleAccess.REPORTS,
                this::openReportsWindow));

        // Bottom bar
        JPanel bottomBar = new JPanel(new BorderLayout());
        JLabel accessInfo = new JLabel("Allowed modules: " + String.join(", ", currentUser.getAllowedFeatures()));
        accessInfo.setForeground(Color.DARK_GRAY);

        JButton logButton = new JButton("View Activity Log");
        logButton.addActionListener(e -> openActivityLog());

        bottomBar.add(accessInfo, BorderLayout.CENTER);
        bottomBar.add(logButton, BorderLayout.EAST);

        root.add(topBar, BorderLayout.NORTH);
        root.add(moduleGrid, BorderLayout.CENTER);
        root.add(bottomBar, BorderLayout.SOUTH);

        add(root);
    }

    private JButton createModuleButton(String title, String featureKey, Runnable onAllowed) {
        boolean allowed = currentUser.canAccess(featureKey);
        String label = allowed ? title : title + " (Restricted)";

        JButton button = new JButton(label);
        button.setFont(new Font("SansSerif", Font.BOLD, 13));
        if (!allowed) {
            button.setForeground(Color.GRAY);
        }

        button.addActionListener(e -> {
            try {
                Session.requireAccess(featureKey);
                onAllowed.run();
            } catch (AccessDeniedException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Access Denied", JOptionPane.WARNING_MESSAGE);
            }
        });
        return button;
    }

    private void openUserWindow() {
        UserWindow window = new UserWindow(this);
        window.setVisible(true);
    }

    private void openMedicineWindow() {
        MedicineWindow window = new MedicineWindow(this);
        window.setVisible(true);
    }

    private void openPrescriptionWindow() {
        CustomerPrescriptionWindow window = new CustomerPrescriptionWindow(this);
        window.setVisible(true);
    }

    private void openSupplierWindow() {
        SupplierPurchaseWindow window = new SupplierPurchaseWindow(this);
        window.setVisible(true);
    }

    private void openReportsWindow() {
        ReportsWindow window = new ReportsWindow(this);
        window.setVisible(true);
    }

    private void showTeammateModule(String moduleName) {
        JOptionPane.showMessageDialog(
                this,
                moduleName + " access granted for " + currentUser.getRole() + ".\n"
                        + "Connect the teammate's " + moduleName + " Swing window here.",
                moduleName,
                JOptionPane.INFORMATION_MESSAGE
        );
    }

    private void openActivityLog() {
        try {
            Session.requireAccess(RoleAccess.MANAGE_USERS);
            ArrayList<String> lines = ActivityLog.readLogs();

            JTextArea textArea = new JTextArea(14, 52);
            textArea.setEditable(false);
            if (lines.isEmpty()) {
                textArea.setText("No activity logged yet.");
            } else {
                textArea.setText(String.join("\n", lines));
            }
            JOptionPane.showMessageDialog(
                    this,
                    new JScrollPane(textArea),
                    "System Activity Log",
                    JOptionPane.PLAIN_MESSAGE
            );
        } catch (AccessDeniedException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Access Denied", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void signOut() {
        Session.end();
        new LoginWindow().setVisible(true);
        dispose();
    }
}
