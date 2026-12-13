package pharmacy.ui;

import pharmacy.auth.RoleAccess;
import pharmacy.auth.UserManager;
import pharmacy.error.AccessDeniedException;
import pharmacy.error.DuplicateUserException;
import pharmacy.error.InvalidInputException;
import pharmacy.model.User;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.sql.SQLException;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;

// Admin screen to add, view, update, deactivate/activate, delete, search, and filter users.
public class UserWindow extends JDialog {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final UserManager userManager = new UserManager();

    // Search and filter controls
    private final JTextField searchField = new JTextField(16);
    private final JComboBox<String> roleFilterBox = new JComboBox<>(
            new String[] { "ALL", "ADMIN", "PHARMACIST", "CASHIER" });
    private final JComboBox<String> statusFilterBox = new JComboBox<>(
            new String[] { "ALL", "ACTIVE", "INACTIVE" });
    private final JLabel summaryLabel = new JLabel(" ");

    // Table
    private final DefaultTableModel tableModel = new DefaultTableModel(
            new String[] { "ID", "Full Name", "Username", "Email", "Role", "Status", "Last Login" }, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable userTable = new JTable(tableModel);

    // User form fields
    private final JTextField fullNameField = new JTextField();
    private final JTextField usernameField = new JTextField();
    private final JTextField emailField = new JTextField();
    private final JPasswordField passwordField = new JPasswordField();
    private final JComboBox<String> roleBox = new JComboBox<>(RoleAccess.getAllRoles());

    private int selectedUserId = -1;
    private boolean selectedUserActive = true;

    public UserWindow(JFrame parent) {
        super(parent, "User Management & Roles", true);
        setSize(860, 560);
        setLocationRelativeTo(parent);

        buildLayout();
        loadUsers();
    }

    private void buildLayout() {
        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));

        // Top search & filter bar
        JPanel topPanel = new JPanel(new BorderLayout(6, 6));
        JPanel filterBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        filterBar.add(new JLabel("Search:"));
        filterBar.add(searchField);
        filterBar.add(new JLabel("Role:"));
        filterBar.add(roleFilterBox);
        filterBar.add(new JLabel("Status:"));
        filterBar.add(statusFilterBox);

        JButton searchButton = new JButton("Filter");
        JButton resetButton = new JButton("Reset");
        searchButton.addActionListener(e -> loadUsers());
        resetButton.addActionListener(e -> {
            searchField.setText("");
            roleFilterBox.setSelectedIndex(0);
            statusFilterBox.setSelectedIndex(0);
            loadUsers();
        });
        filterBar.add(searchButton);
        filterBar.add(resetButton);

        topPanel.add(filterBar, BorderLayout.NORTH);
        topPanel.add(summaryLabel, BorderLayout.SOUTH);

        // Center table
        userTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        userTable.setRowHeight(24);
        userTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                fillFormFromSelectedRow();
            }
        });

        // Bottom form + action buttons
        JPanel bottomPanel = new JPanel(new BorderLayout(8, 8));
        bottomPanel.setBorder(BorderFactory.createTitledBorder("User Details"));

        JPanel fields = new JPanel(new GridLayout(3, 4, 8, 8));
        fields.add(new JLabel("Full Name:"));
        fields.add(fullNameField);
        fields.add(new JLabel("Username:"));
        fields.add(usernameField);

        fields.add(new JLabel("Email:"));
        fields.add(emailField);
        fields.add(new JLabel("Role:"));
        fields.add(roleBox);

        fields.add(new JLabel("Password (blank = keep on edit):"));
        fields.add(passwordField);
        fields.add(new JLabel(""));
        fields.add(new JLabel(""));

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        JButton addButton = new JButton("Add User");
        JButton updateButton = new JButton("Update User");
        JButton toggleActiveButton = new JButton("Activate / Deactivate");
        JButton deleteButton = new JButton("Delete");
        JButton clearButton = new JButton("Clear");

        addButton.addActionListener(e -> handleAddUser());
        updateButton.addActionListener(e -> handleUpdateUser());
        toggleActiveButton.addActionListener(e -> handleToggleActive());
        deleteButton.addActionListener(e -> handleDeleteUser());
        clearButton.addActionListener(e -> clearForm());

        buttons.add(addButton);
        buttons.add(updateButton);
        buttons.add(toggleActiveButton);
        buttons.add(deleteButton);
        buttons.add(clearButton);

        bottomPanel.add(fields, BorderLayout.CENTER);
        bottomPanel.add(buttons, BorderLayout.SOUTH);

        root.add(topPanel, BorderLayout.NORTH);
        root.add(new JScrollPane(userTable), BorderLayout.CENTER);
        root.add(bottomPanel, BorderLayout.SOUTH);

        add(root);
    }

    private void loadUsers() {
        try {
            String keyword = searchField.getText();
            String role = (String) roleFilterBox.getSelectedItem();
            String status = (String) statusFilterBox.getSelectedItem();

            ArrayList<User> list = userManager.findUsers(keyword, role, status);
            tableModel.setRowCount(0);

            for (User u : list) {
                String lastLogin = u.getLastLogin() != null ? u.getLastLogin().format(TIME_FORMAT) : "Never";
                tableModel.addRow(new Object[] {
                        u.getUserId(),
                        u.getFullName(),
                        u.getUsername(),
                        u.getEmail(),
                        u.getRole(),
                        u.isActive() ? "Active" : "Inactive",
                        lastLogin
                });
            }

            HashMap<String, Integer> counts = userManager.countUsersByRole();
            summaryLabel.setText(String.format(
                    "Showing %d user(s)  |  Admins: %d, Pharmacists: %d, Cashiers: %d",
                    list.size(),
                    counts.getOrDefault("ADMIN", 0),
                    counts.getOrDefault("PHARMACIST", 0),
                    counts.getOrDefault("CASHIER", 0)
            ));
        } catch (AccessDeniedException | SQLException ex) {
            showError(ex.getMessage());
        }
    }

    private void fillFormFromSelectedRow() {
        int row = userTable.getSelectedRow();
        if (row < 0) {
            return;
        }
        selectedUserId = (int) tableModel.getValueAt(row, 0);
        fullNameField.setText((String) tableModel.getValueAt(row, 1));
        usernameField.setText((String) tableModel.getValueAt(row, 2));
        emailField.setText((String) tableModel.getValueAt(row, 3));
        roleBox.setSelectedItem(tableModel.getValueAt(row, 4));
        selectedUserActive = "Active".equals(tableModel.getValueAt(row, 5));
        passwordField.setText("");
    }

    private void handleAddUser() {
        try {
            userManager.addUser(
                    fullNameField.getText(),
                    usernameField.getText(),
                    emailField.getText(),
                    new String(passwordField.getPassword()),
                    (String) roleBox.getSelectedItem()
            );
            JOptionPane.showMessageDialog(this, "User added successfully.");
            clearForm();
            loadUsers();
        } catch (AccessDeniedException | InvalidInputException | DuplicateUserException | SQLException ex) {
            showError(ex.getMessage());
        }
    }

    private void handleUpdateUser() {
        if (selectedUserId < 0) {
            showError("Select a user from the table first.");
            return;
        }
        try {
            userManager.updateUser(
                    selectedUserId,
                    fullNameField.getText(),
                    usernameField.getText(),
                    emailField.getText(),
                    new String(passwordField.getPassword()),
                    (String) roleBox.getSelectedItem()
            );
            JOptionPane.showMessageDialog(this, "User updated successfully.");
            clearForm();
            loadUsers();
        } catch (AccessDeniedException | InvalidInputException | DuplicateUserException | SQLException ex) {
            showError(ex.getMessage());
        }
    }

    private void handleToggleActive() {
        if (selectedUserId < 0) {
            showError("Select a user from the table first.");
            return;
        }
        boolean nextState = !selectedUserActive;
        String action = nextState ? "activate" : "deactivate";
        int confirm = JOptionPane.showConfirmDialog(
                this,
                "Are you sure you want to " + action + " this user?",
                "Confirm Status Change",
                JOptionPane.YES_NO_OPTION
        );
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            userManager.setUserActive(selectedUserId, nextState);
            clearForm();
            loadUsers();
        } catch (AccessDeniedException | InvalidInputException | SQLException ex) {
            showError(ex.getMessage());
        }
    }

    private void handleDeleteUser() {
        if (selectedUserId < 0) {
            showError("Select a user from the table first.");
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(
                this,
                "Permanently delete this user? You can also deactivate instead.",
                "Confirm Delete",
                JOptionPane.YES_NO_OPTION
        );
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            userManager.deleteUser(selectedUserId);
            clearForm();
            loadUsers();
        } catch (AccessDeniedException | InvalidInputException | SQLException ex) {
            showError(ex.getMessage());
        }
    }

    private void clearForm() {
        selectedUserId = -1;
        selectedUserActive = true;
        fullNameField.setText("");
        usernameField.setText("");
        emailField.setText("");
        passwordField.setText("");
        roleBox.setSelectedIndex(0);
        userTable.clearSelection();
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Notice", JOptionPane.WARNING_MESSAGE);
    }
}
