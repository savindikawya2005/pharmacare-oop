package pharmacy.ui;

import pharmacy.error.AccessDeniedException;
import pharmacy.error.DuplicateSupplierException;
import pharmacy.error.InvalidInputException;
import pharmacy.model.Supplier;
import pharmacy.model.SupplierType;
import pharmacy.supplier.SupplierManager;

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
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;

// Tab 1: Manage pharmaceutical suppliers (Add, View, Search, Filter, Update, Activate/Deactivate, Delete).
public class SupplierPanel extends JPanel {

    private final SupplierManager supplierManager;
    private final Runnable onSuppliersChanged;

    // Top search & filter controls
    private final JTextField searchField = new JTextField(16);
    private final JComboBox<Object> typeFilterBox = new JComboBox<>();
    private final JComboBox<String> statusFilterBox = new JComboBox<>(
            new String[] { "ALL", "ACTIVE", "INACTIVE" });
    private final JLabel summaryLabel = new JLabel(" ");

    // Suppliers table
    private final DefaultTableModel tableModel = new DefaultTableModel(
            new String[] { "ID", "Code", "Company Name", "Contact Person", "Phone",
                    "Email", "Type", "Payment Terms", "Status" }, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable supplierTable = new JTable(tableModel);

    // Supplier details form
    private final JTextField codeField = new JTextField();
    private final JTextField companyField = new JTextField();
    private final JTextField contactField = new JTextField();
    private final JTextField phoneField = new JTextField();
    private final JTextField emailField = new JTextField();
    private final JComboBox<SupplierType> typeBox = new JComboBox<>(SupplierType.values());
    private final JTextField paymentTermsField = new JTextField("Net 30 Days");
    private final JTextField addressField = new JTextField();
    private final JTextField notesField = new JTextField();

    private ArrayList<Supplier> currentList = new ArrayList<>();
    private int selectedSupplierId = -1;
    private boolean selectedSupplierActive = true;

    public SupplierPanel(SupplierManager supplierManager, Runnable onSuppliersChanged) {
        this.supplierManager = supplierManager;
        this.onSuppliersChanged = onSuppliersChanged;

        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        buildLayout();
        loadSuppliers();
    }

    private void buildLayout() {
        typeFilterBox.addItem("ALL");
        for (SupplierType type : SupplierType.values()) {
            typeFilterBox.addItem(type);
        }

        // Top search & filter bar
        JPanel topPanel = new JPanel(new BorderLayout(6, 6));
        JPanel filterBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        filterBar.add(new JLabel("Search:"));
        filterBar.add(searchField);
        filterBar.add(new JLabel("Type:"));
        filterBar.add(typeFilterBox);
        filterBar.add(new JLabel("Status:"));
        filterBar.add(statusFilterBox);

        JButton filterBtn = new JButton("Filter");
        JButton resetBtn = new JButton("Reset");
        filterBtn.addActionListener(e -> loadSuppliers());
        resetBtn.addActionListener(e -> {
            searchField.setText("");
            typeFilterBox.setSelectedIndex(0);
            statusFilterBox.setSelectedIndex(0);
            loadSuppliers();
        });

        filterBar.add(filterBtn);
        filterBar.add(resetBtn);

        topPanel.add(filterBar, BorderLayout.NORTH);
        topPanel.add(summaryLabel, BorderLayout.SOUTH);

        // Center table
        supplierTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        supplierTable.setRowHeight(24);
        supplierTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                fillFormFromSelectedRow();
            }
        });

        // Bottom Add / Edit form
        JPanel bottomPanel = new JPanel(new BorderLayout(8, 8));
        bottomPanel.setBorder(BorderFactory.createTitledBorder("Supplier Details (Add / Edit)"));

        JPanel fields = new JPanel(new GridLayout(5, 4, 8, 6));
        fields.add(new JLabel("Supplier Code:*"));
        fields.add(codeField);
        fields.add(new JLabel("Company Name:*"));
        fields.add(companyField);

        fields.add(new JLabel("Contact Person:*"));
        fields.add(contactField);
        fields.add(new JLabel("Phone:*"));
        fields.add(phoneField);

        fields.add(new JLabel("Email:"));
        fields.add(emailField);
        fields.add(new JLabel("Supplier Type:"));
        fields.add(typeBox);

        fields.add(new JLabel("Payment Terms:"));
        fields.add(paymentTermsField);
        fields.add(new JLabel("Address:"));
        fields.add(addressField);

        fields.add(new JLabel("Notes:"));
        fields.add(notesField);
        fields.add(new JLabel(" "));
        fields.add(new JLabel("(* required fields)"));

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        JButton addButton = new JButton("Add Supplier");
        JButton updateButton = new JButton("Update Supplier");
        JButton toggleActiveButton = new JButton("Activate / Deactivate");
        JButton deleteButton = new JButton("Delete");
        JButton clearButton = new JButton("Clear");

        addButton.addActionListener(e -> handleAddSupplier());
        updateButton.addActionListener(e -> handleUpdateSupplier());
        toggleActiveButton.addActionListener(e -> handleToggleActive());
        deleteButton.addActionListener(e -> handleDeleteSupplier());
        clearButton.addActionListener(e -> clearForm());

        buttons.add(addButton);
        buttons.add(updateButton);
        buttons.add(toggleActiveButton);
        buttons.add(deleteButton);
        buttons.add(clearButton);

        bottomPanel.add(fields, BorderLayout.CENTER);
        bottomPanel.add(buttons, BorderLayout.SOUTH);

        add(topPanel, BorderLayout.NORTH);
        add(new JScrollPane(supplierTable), BorderLayout.CENTER);
        add(bottomPanel, BorderLayout.SOUTH);
    }

    public void loadSuppliers() {
        try {
            String keyword = searchField.getText();
            Object selectedType = typeFilterBox.getSelectedItem();
            SupplierType typeFilter = (selectedType instanceof SupplierType) ? (SupplierType) selectedType : null;
            String statusFilter = (String) statusFilterBox.getSelectedItem();

            currentList = supplierManager.findSuppliers(keyword, statusFilter, typeFilter);
            tableModel.setRowCount(0);

            int activeCount = 0;
            for (Supplier s : currentList) {
                if (s.isActive()) {
                    activeCount++;
                }
                tableModel.addRow(new Object[] {
                        s.getSupplierId(),
                        s.getSupplierCode(),
                        s.getCompanyName(),
                        s.getContactPerson(),
                        s.getPhone(),
                        s.getEmail().isEmpty() ? "-" : s.getEmail(),
                        s.getSupplierType(),
                        s.getPaymentTerms().isEmpty() ? "-" : s.getPaymentTerms(),
                        s.isActive() ? "Active" : "Inactive"
                });
            }

            HashMap<SupplierType, Integer> counts = supplierManager.countSuppliersByType();
            summaryLabel.setText(String.format(
                    "Showing %d supplier(s) (%d active)  |  Manufacturers: %d, Distributors: %d, Wholesalers: %d",
                    currentList.size(),
                    activeCount,
                    counts.getOrDefault(SupplierType.MANUFACTURER, 0),
                    counts.getOrDefault(SupplierType.DISTRIBUTOR, 0),
                    counts.getOrDefault(SupplierType.WHOLESALER, 0)
            ));
        } catch (AccessDeniedException | SQLException ex) {
            showError(ex.getMessage());
        }
    }

    private void fillFormFromSelectedRow() {
        int row = supplierTable.getSelectedRow();
        if (row < 0 || row >= currentList.size()) {
            return;
        }
        Supplier s = currentList.get(row);
        selectedSupplierId = s.getSupplierId();
        selectedSupplierActive = s.isActive();

        codeField.setText(s.getSupplierCode());
        companyField.setText(s.getCompanyName());
        contactField.setText(s.getContactPerson());
        phoneField.setText(s.getPhone());
        emailField.setText(s.getEmail());
        typeBox.setSelectedItem(s.getSupplierType());
        paymentTermsField.setText(s.getPaymentTerms());
        addressField.setText(s.getAddress());
        notesField.setText(s.getNotes());
    }

    private void handleAddSupplier() {
        try {
            supplierManager.addSupplier(
                    codeField.getText(),
                    companyField.getText(),
                    contactField.getText(),
                    phoneField.getText(),
                    emailField.getText(),
                    addressField.getText(),
                    (SupplierType) typeBox.getSelectedItem(),
                    paymentTermsField.getText(),
                    notesField.getText()
            );
            JOptionPane.showMessageDialog(this, "Supplier added successfully.");
            clearForm();
            loadSuppliers();
            notifyChanged();
        } catch (AccessDeniedException | InvalidInputException | DuplicateSupplierException | SQLException ex) {
            showError(ex.getMessage());
        }
    }

    private void handleUpdateSupplier() {
        if (selectedSupplierId < 0) {
            showError("Select a supplier row from the table first.");
            return;
        }
        try {
            supplierManager.updateSupplier(
                    selectedSupplierId,
                    codeField.getText(),
                    companyField.getText(),
                    contactField.getText(),
                    phoneField.getText(),
                    emailField.getText(),
                    addressField.getText(),
                    (SupplierType) typeBox.getSelectedItem(),
                    paymentTermsField.getText(),
                    notesField.getText()
            );
            JOptionPane.showMessageDialog(this, "Supplier updated successfully.");
            clearForm();
            loadSuppliers();
            notifyChanged();
        } catch (AccessDeniedException | InvalidInputException | DuplicateSupplierException | SQLException ex) {
            showError(ex.getMessage());
        }
    }

    private void handleToggleActive() {
        if (selectedSupplierId < 0) {
            showError("Select a supplier row from the table first.");
            return;
        }
        boolean nextState = !selectedSupplierActive;
        String action = nextState ? "activate" : "deactivate";
        int confirm = JOptionPane.showConfirmDialog(
                this,
                "Are you sure you want to " + action + " this supplier?",
                "Confirm Status Change",
                JOptionPane.YES_NO_OPTION
        );
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            supplierManager.setSupplierActive(selectedSupplierId, nextState);
            clearForm();
            loadSuppliers();
            notifyChanged();
        } catch (AccessDeniedException | InvalidInputException | SQLException ex) {
            showError(ex.getMessage());
        }
    }

    private void handleDeleteSupplier() {
        if (selectedSupplierId < 0) {
            showError("Select a supplier row from the table first.");
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(
                this,
                "Permanently delete this supplier? (Blocked if purchase orders exist; deactivate instead.)",
                "Confirm Delete",
                JOptionPane.YES_NO_OPTION
        );
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            supplierManager.deleteSupplier(selectedSupplierId);
            clearForm();
            loadSuppliers();
            notifyChanged();
        } catch (AccessDeniedException | InvalidInputException | SQLException ex) {
            showError(ex.getMessage());
        }
    }

    private void clearForm() {
        selectedSupplierId = -1;
        selectedSupplierActive = true;
        codeField.setText("");
        companyField.setText("");
        contactField.setText("");
        phoneField.setText("");
        emailField.setText("");
        typeBox.setSelectedIndex(0);
        paymentTermsField.setText("Net 30 Days");
        addressField.setText("");
        notesField.setText("");
        supplierTable.clearSelection();
    }

    private void notifyChanged() {
        if (onSuppliersChanged != null) {
            onSuppliersChanged.run();
        }
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Notice", JOptionPane.WARNING_MESSAGE);
    }
}
