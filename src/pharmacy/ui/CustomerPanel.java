package pharmacy.ui;

import pharmacy.error.AccessDeniedException;
import pharmacy.error.DuplicateCustomerException;
import pharmacy.error.InvalidInputException;
import pharmacy.model.Customer;
import pharmacy.prescription.CustomerManager;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;

// Tab 1: Manage customer profiles (Add, View, Search, Filter, Update, Activate/Deactivate, Delete).
public class CustomerPanel extends JPanel {

    private final CustomerManager customerManager;

    // Search and filter controls
    private final JTextField searchField = new JTextField(18);
    private final JComboBox<String> filterBox = new JComboBox<String>(
            new String[] { "ALL", "ACTIVE", "INACTIVE", "HAS_ALLERGIES" });
    private final JLabel summaryLabel = new JLabel(" ");

    // Customers table
    private final DefaultTableModel tableModel = new DefaultTableModel(
            new String[] { "ID", "Full Name", "Phone", "NIC", "Email", "DOB", "Age", "Allergies", "Status" }, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable customerTable = new JTable(tableModel);

    // Input form fields
    private final JTextField nameField = new JTextField();
    private final JTextField phoneField = new JTextField();
    private final JTextField nicField = new JTextField();
    private final JTextField emailField = new JTextField();
    private final JTextField dobField = new JTextField();
    private final JTextField addressField = new JTextField();
    private final JTextField allergiesField = new JTextField("None");
    private final JTextField notesField = new JTextField();

    private ArrayList<Customer> currentList = new ArrayList<Customer>();
    private int selectedCustomerId = -1;
    private boolean selectedCustomerActive = true;

    public CustomerPanel(CustomerManager customerManager) {
        this.customerManager = customerManager;
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        buildLayout();
        loadCustomers();
    }

    private void buildLayout() {
        // Top search & filter bar
        JPanel topPanel = new JPanel(new BorderLayout(6, 6));
        JPanel filterBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        filterBar.add(new JLabel("Search:"));
        filterBar.add(searchField);
        filterBar.add(new JLabel("Filter:"));
        filterBar.add(filterBox);

        JButton filterBtn = new JButton("Filter");
        JButton resetBtn = new JButton("Reset");

        filterBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                loadCustomers();
            }
        });

        resetBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                searchField.setText("");
                filterBox.setSelectedIndex(0);
                loadCustomers();
            }
        });

        filterBar.add(filterBtn);
        filterBar.add(resetBtn);

        topPanel.add(filterBar, BorderLayout.NORTH);
        topPanel.add(summaryLabel, BorderLayout.SOUTH);

        // Center table
        customerTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        customerTable.setRowHeight(24);
        customerTable.getSelectionModel().addListSelectionListener(new ListSelectionListener() {
            @Override
            public void valueChanged(ListSelectionEvent e) {
                if (!e.getValueIsAdjusting()) {
                    fillFormFromSelectedRow();
                }
            }
        });

        // Bottom customer details form
        JPanel bottomPanel = new JPanel(new BorderLayout(8, 8));
        bottomPanel.setBorder(BorderFactory.createTitledBorder("Customer Profile Details"));

        JPanel fields = new JPanel(new GridLayout(4, 4, 8, 8));
        fields.add(new JLabel("Full Name *:"));
        fields.add(nameField);
        fields.add(new JLabel("Phone *:"));
        fields.add(phoneField);

        fields.add(new JLabel("NIC *:"));
        fields.add(nicField);
        fields.add(new JLabel("Email:"));
        fields.add(emailField);

        fields.add(new JLabel("DOB (yyyy-MM-dd):"));
        fields.add(dobField);
        fields.add(new JLabel("Address:"));
        fields.add(addressField);

        fields.add(new JLabel("Known Allergies:"));
        fields.add(allergiesField);
        fields.add(new JLabel("Medical Notes:"));
        fields.add(notesField);

        // Action buttons
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        JButton addBtn = new JButton("Add Customer");
        JButton updateBtn = new JButton("Update Customer");
        JButton toggleBtn = new JButton("Activate / Deactivate");
        JButton deleteBtn = new JButton("Delete");
        JButton clearBtn = new JButton("Clear");

        addBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                addCustomer();
            }
        });

        updateBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                updateCustomer();
            }
        });

        toggleBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                toggleCustomerStatus();
            }
        });

        deleteBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                deleteCustomer();
            }
        });

        clearBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                clearForm();
            }
        });

        buttons.add(addBtn);
        buttons.add(updateBtn);
        buttons.add(toggleBtn);
        buttons.add(deleteBtn);
        buttons.add(clearBtn);

        bottomPanel.add(fields, BorderLayout.CENTER);
        bottomPanel.add(buttons, BorderLayout.SOUTH);

        add(topPanel, BorderLayout.NORTH);
        add(new JScrollPane(customerTable), BorderLayout.CENTER);
        add(bottomPanel, BorderLayout.SOUTH);
    }

    // Loads customer rows from the database and refreshes the summary bar
    public void loadCustomers() {
        try {
            String keyword = searchField.getText();
            String statusFilter = (String) filterBox.getSelectedItem();

            currentList = customerManager.findCustomers(keyword, statusFilter);
            tableModel.setRowCount(0);

            for (int i = 0; i < currentList.size(); i++) {
                Customer c = currentList.get(i);
                String dobText = (c.getDateOfBirth() != null) ? c.getDateOfBirth().toString() : "-";
                String ageText = (c.getAge() >= 0) ? String.valueOf(c.getAge()) : "-";
                String statusText = c.isActive() ? "Active" : "Inactive";

                tableModel.addRow(new Object[] {
                        c.getCustomerId(),
                        c.getFullName(),
                        c.getPhone(),
                        c.getNic(),
                        c.getEmail(),
                        dobText,
                        ageText,
                        c.getAllergies(),
                        statusText
                });
            }

            HashMap<String, Integer> counts = customerManager.countCustomersByStatus();
            summaryLabel.setText("Showing " + currentList.size() + " customer(s)   |   "
                    + "Total: " + counts.get("TOTAL")
                    + "   |   Active: " + counts.get("ACTIVE")
                    + "   |   Inactive: " + counts.get("INACTIVE")
                    + "   |   With Allergies: " + counts.get("ALLERGIES"));
        } catch (AccessDeniedException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Access Denied", JOptionPane.WARNING_MESSAGE);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this,
                    "Database error while loading customers:\n" + ex.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void fillFormFromSelectedRow() {
        int row = customerTable.getSelectedRow();
        if (row < 0 || row >= currentList.size()) {
            return;
        }
        Customer c = currentList.get(row);
        selectedCustomerId = c.getCustomerId();
        selectedCustomerActive = c.isActive();

        nameField.setText(c.getFullName());
        phoneField.setText(c.getPhone());
        nicField.setText(c.getNic());
        emailField.setText(c.getEmail());
        dobField.setText(c.getDateOfBirth() != null ? c.getDateOfBirth().toString() : "");
        addressField.setText(c.getAddress());
        allergiesField.setText(c.getAllergies());
        notesField.setText(c.getNotes());
    }

    private void addCustomer() {
        try {
            customerManager.addCustomer(
                    nameField.getText(),
                    phoneField.getText(),
                    nicField.getText(),
                    emailField.getText(),
                    dobField.getText(),
                    addressField.getText(),
                    allergiesField.getText(),
                    notesField.getText()
            );
            JOptionPane.showMessageDialog(this, "Customer added successfully.", "Success",
                    JOptionPane.INFORMATION_MESSAGE);
            clearForm();
            loadCustomers();
        } catch (InvalidInputException | DuplicateCustomerException | AccessDeniedException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Cannot Add Customer",
                    JOptionPane.WARNING_MESSAGE);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Database error: " + ex.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void updateCustomer() {
        if (selectedCustomerId <= 0) {
            JOptionPane.showMessageDialog(this, "Please select a customer from the table first.",
                    "No Selection", JOptionPane.WARNING_MESSAGE);
            return;
        }
        try {
            customerManager.updateCustomer(
                    selectedCustomerId,
                    nameField.getText(),
                    phoneField.getText(),
                    nicField.getText(),
                    emailField.getText(),
                    dobField.getText(),
                    addressField.getText(),
                    allergiesField.getText(),
                    notesField.getText()
            );
            JOptionPane.showMessageDialog(this, "Customer profile updated.", "Success",
                    JOptionPane.INFORMATION_MESSAGE);
            clearForm();
            loadCustomers();
        } catch (InvalidInputException | DuplicateCustomerException | AccessDeniedException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Cannot Update Customer",
                    JOptionPane.WARNING_MESSAGE);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Database error: " + ex.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void toggleCustomerStatus() {
        if (selectedCustomerId <= 0) {
            JOptionPane.showMessageDialog(this, "Please select a customer first.",
                    "No Selection", JOptionPane.WARNING_MESSAGE);
            return;
        }
        boolean newStatus = !selectedCustomerActive;
        String actionText = newStatus ? "activate" : "deactivate";

        int confirm = JOptionPane.showConfirmDialog(this,
                "Are you sure you want to " + actionText + " this customer?",
                "Confirm Status Change", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            customerManager.setCustomerActive(selectedCustomerId, newStatus);
            JOptionPane.showMessageDialog(this, "Customer status updated.", "Success",
                    JOptionPane.INFORMATION_MESSAGE);
            clearForm();
            loadCustomers();
        } catch (InvalidInputException | AccessDeniedException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Action Blocked",
                    JOptionPane.WARNING_MESSAGE);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Database error: " + ex.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void deleteCustomer() {
        if (selectedCustomerId <= 0) {
            JOptionPane.showMessageDialog(this, "Please select a customer to delete.",
                    "No Selection", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(this,
                "Delete this customer permanently? (Only allowed if they have no prescriptions.)",
                "Confirm Delete", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            customerManager.deleteCustomer(selectedCustomerId);
            JOptionPane.showMessageDialog(this, "Customer deleted.", "Deleted",
                    JOptionPane.INFORMATION_MESSAGE);
            clearForm();
            loadCustomers();
        } catch (InvalidInputException | AccessDeniedException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Cannot Delete",
                    JOptionPane.WARNING_MESSAGE);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Database error: " + ex.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void clearForm() {
        selectedCustomerId = -1;
        selectedCustomerActive = true;
        customerTable.clearSelection();
        nameField.setText("");
        phoneField.setText("");
        nicField.setText("");
        emailField.setText("");
        dobField.setText("");
        addressField.setText("");
        allergiesField.setText("None");
        notesField.setText("");
    }
}
