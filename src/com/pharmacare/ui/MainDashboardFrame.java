package com.pharmacare.ui;

import com.pharmacare.model.user.User;
import java.awt.BorderLayout;
import java.awt.Font;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.SwingConstants;

public class MainDashboardFrame extends JFrame {
    private final User currentUser;

    public MainDashboardFrame(User currentUser) {
        this.currentUser = currentUser;

        setTitle("PharmaCare Dashboard — " + currentUser.getRoleName());
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1050, 680);
        setLocationRelativeTo(null);

        JPanel root = new JPanel(new BorderLayout());

        // Top header bar
        JPanel header = new JPanel(new BorderLayout());
        header.setBorder(BorderFactory.createEmptyBorder(10, 16, 10, 16));
        JLabel welcomeLabel = new JLabel(
            "Logged in as: " + currentUser.getFullName() + " [" + currentUser.getRoleName() + "]");
        welcomeLabel.setFont(new Font("SansSerif", Font.BOLD, 14));
        header.add(welcomeLabel, BorderLayout.WEST);

        JButton logoutBtn = new JButton("Logout");
        logoutBtn.addActionListener(e -> {
            new LoginFrame().setVisible(true);
            dispose();
        });
        header.add(logoutBtn, BorderLayout.EAST);
        root.add(header, BorderLayout.NORTH);

        // Role-filtered module tabs
        JTabbedPane tabs = new JTabbedPane();
        for (String module : currentUser.getAccessibleModules()) {
            tabs.addTab(module, buildPanelForModule(module));
        }
        root.add(tabs, BorderLayout.CENTER);

        setContentPane(root);
    }

    /**
     * Members 2-6 will replace each placeholder below with their real JPanel
     * during Phase 2/3 integration (e.g., return new InventoryPanel(currentUser);).
     */
    private JPanel buildPanelForModule(String module) {
        switch (module) {
            case User.MOD_INVENTORY:
                return createPlaceholder("Inventory & Batches Module (Assigned to Member 2)");
            case User.MOD_SUPPLIERS:
                return createPlaceholder("Suppliers & Restock Module (Assigned to Member 3)");
            case User.MOD_PRESCRIPTIONS:
                return createPlaceholder("Patients & Prescriptions Module (Assigned to Member 4)");
            case User.MOD_BILLING:
                return createPlaceholder("POS & Billing Module (Assigned to Member 5)");
            case User.MOD_USERS:
                return createPlaceholder("Admin User Management Module (Assigned to Member 6)");
            case User.MOD_REPORTS:
                return createPlaceholder("Reports & Audit Logs Module (Assigned to Member 6)");
            default:
                return createPlaceholder("Module: " + module);
        }
    }

    private JPanel createPlaceholder(String text) {
        JPanel panel = new JPanel(new BorderLayout());
        JLabel label = new JLabel(text, SwingConstants.CENTER);
        label.setFont(new Font("SansSerif", Font.PLAIN, 16));
        panel.add(label, BorderLayout.CENTER);
        return panel;
    }
}