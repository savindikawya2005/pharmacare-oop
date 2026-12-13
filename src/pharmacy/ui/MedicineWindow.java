package pharmacy.ui;

import pharmacy.auth.Session;
import pharmacy.error.AccessDeniedException;
import pharmacy.error.DuplicateMedicineException;
import pharmacy.error.InvalidInputException;
import pharmacy.inventory.InventoryManager;
import pharmacy.model.Medicine;
import pharmacy.model.MedicineCategory;
import pharmacy.model.User;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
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

// Main Medicine & Inventory Management window (Medicines CRUD, Batches & Adjustments, Stock Alerts).
public class MedicineWindow extends JDialog {

    private final InventoryManager inventoryManager = new InventoryManager();
    private final boolean canEdit;

    private final JTabbedPane tabbedPane = new JTabbedPane();

    // Tab 1: Search & Filter
    private final JTextField searchField = new JTextField(16);
    private final JComboBox<Object> categoryFilterBox = new JComboBox<>();
    private final JComboBox<String> statusFilterBox = new JComboBox<>(
            new String[] { "ALL", "ACTIVE", "LOW_STOCK", "OUT_OF_STOCK", "RX_ONLY", "INACTIVE" });
    private final JLabel summaryLabel = new JLabel(" ");

    // Tab 1: Medicines Table
    private final DefaultTableModel medicineModel = new DefaultTableModel(
            new String[] { "ID", "Code", "Name", "Strength", "Category", "Manufacturer",
                    "Price (LKR)", "Reorder", "Saleable Stock", "Expired Qty", "Rx", "Status" },
            0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable medicineTable = new JTable(medicineModel);

    // Tab 1: Add / Edit Medicine Form
    private final JTextField codeField = new JTextField();
    private final JTextField nameField = new JTextField();
    private final JTextField strengthField = new JTextField();
    private final JComboBox<MedicineCategory> categoryBox = new JComboBox<>(MedicineCategory.values());
    private final JTextField manufacturerField = new JTextField();
    private final JTextField priceField = new JTextField();
    private final JTextField reorderField = new JTextField("20");
    private final JCheckBox rxCheckBox = new JCheckBox("Prescription Required");

    private final JButton addButton = new JButton("Add Medicine");
    private final JButton updateButton = new JButton("Update Medicine");
    private final JButton toggleActiveButton = new JButton("Activate / Deactivate");
    private final JButton deleteButton = new JButton("Delete");

    // Tab 2 & Tab 3 panels
    private BatchStockPanel batchStockPanel;
    private StockAlertPanel stockAlertPanel;

    private int selectedMedicineId = -1;
    private boolean selectedMedicineActive = true;

    public MedicineWindow(JFrame parent) {
        super(parent, "Medicine & Inventory Management", true);
        setSize(980, 620);
        setLocationRelativeTo(parent);

        User currentUser = Session.getCurrentUser();
        this.canEdit = currentUser != null
                && ("ADMIN".equalsIgnoreCase(currentUser.getRole())
                || "PHARMACIST".equalsIgnoreCase(currentUser.getRole()));

        buildLayout();
        applyRolePermissions();
        loadMedicines();
    }

    private void buildLayout() {
        JPanel medicinesTab = buildMedicinesTab();
        batchStockPanel = new BatchStockPanel(inventoryManager, this::loadMedicines);
        stockAlertPanel = new StockAlertPanel(inventoryManager);

        tabbedPane.addTab("Medicines & Stock", medicinesTab);
        tabbedPane.addTab("Batches & Adjustments", batchStockPanel);
        tabbedPane.addTab("Stock Alerts", stockAlertPanel);

        tabbedPane.addChangeListener(e -> {
            int index = tabbedPane.getSelectedIndex();
            if (index == 0) {
                loadMedicines();
            } else if (index == 1) {
                batchStockPanel.reloadData(selectedMedicineId > 0 ? selectedMedicineId : null);
            } else if (index == 2) {
                stockAlertPanel.loadAlerts();
            }
        });

        add(tabbedPane);
    }

    private JPanel buildMedicinesTab() {
        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        // Top search & filter bar
        categoryFilterBox.addItem("ALL");
        for (MedicineCategory cat : MedicineCategory.values()) {
            categoryFilterBox.addItem(cat);
        }

        JPanel topPanel = new JPanel(new BorderLayout(6, 6));
        JPanel filterBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        filterBar.add(new JLabel("Search:"));
        filterBar.add(searchField);
        filterBar.add(new JLabel("Category:"));
        filterBar.add(categoryFilterBox);
        filterBar.add(new JLabel("Filter:"));
        filterBar.add(statusFilterBox);

        JButton searchButton = new JButton("Filter");
        JButton resetButton = new JButton("Reset");
        JButton inspectBatchesButton = new JButton("Inspect Batches");

        searchButton.addActionListener(e -> loadMedicines());
        resetButton.addActionListener(e -> {
            searchField.setText("");
            categoryFilterBox.setSelectedIndex(0);
            statusFilterBox.setSelectedIndex(0);
            loadMedicines();
        });
        inspectBatchesButton.addActionListener(e -> openBatchesForSelected());

        filterBar.add(searchButton);
        filterBar.add(resetButton);
        filterBar.add(inspectBatchesButton);

        topPanel.add(filterBar, BorderLayout.NORTH);
        topPanel.add(summaryLabel, BorderLayout.SOUTH);

        // Center table
        medicineTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        medicineTable.setRowHeight(24);
        medicineTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                fillFormFromSelectedRow();
            }
        });

        // Bottom Add / Edit form
        JPanel bottomPanel = new JPanel(new BorderLayout(8, 8));
        String title = canEdit ? "Medicine Details (Add / Edit)" : "Medicine Details (View Only for Cashier)";
        bottomPanel.setBorder(BorderFactory.createTitledBorder(title));

        JPanel fields = new JPanel(new GridLayout(4, 4, 8, 6));
        fields.add(new JLabel("Medicine Code:"));
        fields.add(codeField);
        fields.add(new JLabel("Medicine Name:"));
        fields.add(nameField);

        fields.add(new JLabel("Strength / Dosage:"));
        fields.add(strengthField);
        fields.add(new JLabel("Category:"));
        fields.add(categoryBox);

        fields.add(new JLabel("Manufacturer:"));
        fields.add(manufacturerField);
        fields.add(new JLabel("Selling Price (LKR):"));
        fields.add(priceField);

        fields.add(new JLabel("Reorder Level:"));
        fields.add(reorderField);
        fields.add(new JLabel("Dispensing Rule:"));
        fields.add(rxCheckBox);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        JButton clearButton = new JButton("Clear");

        addButton.addActionListener(e -> handleAddMedicine());
        updateButton.addActionListener(e -> handleUpdateMedicine());
        toggleActiveButton.addActionListener(e -> handleToggleActive());
        deleteButton.addActionListener(e -> handleDeleteMedicine());
        clearButton.addActionListener(e -> clearForm());

        buttons.add(addButton);
        buttons.add(updateButton);
        buttons.add(toggleActiveButton);
        buttons.add(deleteButton);
        buttons.add(clearButton);

        bottomPanel.add(fields, BorderLayout.CENTER);
        bottomPanel.add(buttons, BorderLayout.SOUTH);

        root.add(topPanel, BorderLayout.NORTH);
        root.add(new JScrollPane(medicineTable), BorderLayout.CENTER);
        root.add(bottomPanel, BorderLayout.SOUTH);

        return root;
    }

    private void applyRolePermissions() {
        codeField.setEditable(canEdit);
        nameField.setEditable(canEdit);
        strengthField.setEditable(canEdit);
        categoryBox.setEnabled(canEdit);
        manufacturerField.setEditable(canEdit);
        priceField.setEditable(canEdit);
        reorderField.setEditable(canEdit);
        rxCheckBox.setEnabled(canEdit);
        addButton.setEnabled(canEdit);
        updateButton.setEnabled(canEdit);
        toggleActiveButton.setEnabled(canEdit);
        deleteButton.setEnabled(canEdit);
    }

    private void loadMedicines() {
        try {
            String keyword = searchField.getText();
            Object catChoice = categoryFilterBox.getSelectedItem();
            MedicineCategory category = (catChoice instanceof MedicineCategory) ? (MedicineCategory) catChoice : null;
            String filter = (String) statusFilterBox.getSelectedItem();

            ArrayList<Medicine> list = inventoryManager.findMedicines(keyword, category, filter);
            medicineModel.setRowCount(0);

            int lowStockCount = 0;
            for (Medicine med : list) {
                int saleable = med.getSaleableStock();
                int expired = med.getExpiredStock();
                if (med.isLowStock()) {
                    lowStockCount++;
                }

                String statusText = !med.isActive() ? "Inactive"
                        : (med.isLowStock() ? "Low Stock" : "In Stock");

                medicineModel.addRow(new Object[] {
                        med.getMedicineId(),
                        med.getMedicineCode(),
                        med.getName(),
                        med.getStrength(),
                        med.getCategory(),
                        med.getManufacturer(),
                        String.format("%.2f", med.getSellingPrice()),
                        med.getReorderLevel(),
                        saleable,
                        expired,
                        med.isPrescriptionRequired() ? "Yes" : "No",
                        statusText
                });
            }

            HashMap<MedicineCategory, Integer> counts = inventoryManager.countMedicinesByCategory();
            summaryLabel.setText(String.format(
                    "Showing %d medicine(s)  |  Low/Out-of-stock: %d  |  Tablets: %d, Capsules: %d, Syrups: %d",
                    list.size(),
                    lowStockCount,
                    counts.getOrDefault(MedicineCategory.TABLET, 0),
                    counts.getOrDefault(MedicineCategory.CAPSULE, 0),
                    counts.getOrDefault(MedicineCategory.SYRUP, 0)
            ));
        } catch (AccessDeniedException | SQLException ex) {
            showError(ex.getMessage());
        }
    }

    private void fillFormFromSelectedRow() {
        int row = medicineTable.getSelectedRow();
        if (row < 0) {
            return;
        }
        selectedMedicineId = (int) medicineModel.getValueAt(row, 0);
        codeField.setText((String) medicineModel.getValueAt(row, 1));
        nameField.setText((String) medicineModel.getValueAt(row, 2));
        strengthField.setText((String) medicineModel.getValueAt(row, 3));
        categoryBox.setSelectedItem(medicineModel.getValueAt(row, 4));
        manufacturerField.setText((String) medicineModel.getValueAt(row, 5));
        priceField.setText(String.valueOf(medicineModel.getValueAt(row, 6)));
        reorderField.setText(String.valueOf(medicineModel.getValueAt(row, 7)));
        rxCheckBox.setSelected("Yes".equals(medicineModel.getValueAt(row, 10)));
        selectedMedicineActive = !"Inactive".equals(medicineModel.getValueAt(row, 11));
    }

    private void openBatchesForSelected() {
        if (selectedMedicineId < 0) {
            showError("Select a medicine row first to inspect its batches.");
            return;
        }
        tabbedPane.setSelectedIndex(1);
    }

    private void handleAddMedicine() {
        try {
            inventoryManager.addMedicine(
                    codeField.getText(),
                    nameField.getText(),
                    strengthField.getText(),
                    (MedicineCategory) categoryBox.getSelectedItem(),
                    manufacturerField.getText(),
                    priceField.getText(),
                    reorderField.getText(),
                    rxCheckBox.isSelected()
            );
            JOptionPane.showMessageDialog(this, "Medicine added successfully.");
            clearForm();
            loadMedicines();
        } catch (AccessDeniedException | InvalidInputException | DuplicateMedicineException | SQLException ex) {
            showError(ex.getMessage());
        }
    }

    private void handleUpdateMedicine() {
        if (selectedMedicineId < 0) {
            showError("Select a medicine from the table first.");
            return;
        }
        try {
            inventoryManager.updateMedicine(
                    selectedMedicineId,
                    codeField.getText(),
                    nameField.getText(),
                    strengthField.getText(),
                    (MedicineCategory) categoryBox.getSelectedItem(),
                    manufacturerField.getText(),
                    priceField.getText(),
                    reorderField.getText(),
                    rxCheckBox.isSelected()
            );
            JOptionPane.showMessageDialog(this, "Medicine updated successfully.");
            clearForm();
            loadMedicines();
        } catch (AccessDeniedException | InvalidInputException | DuplicateMedicineException | SQLException ex) {
            showError(ex.getMessage());
        }
    }

    private void handleToggleActive() {
        if (selectedMedicineId < 0) {
            showError("Select a medicine from the table first.");
            return;
        }
        boolean nextState = !selectedMedicineActive;
        String action = nextState ? "activate" : "deactivate";
        int confirm = JOptionPane.showConfirmDialog(
                this,
                "Are you sure you want to " + action + " this medicine?",
                "Confirm Status Change",
                JOptionPane.YES_NO_OPTION
        );
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            inventoryManager.setMedicineActive(selectedMedicineId, nextState);
            clearForm();
            loadMedicines();
        } catch (AccessDeniedException | InvalidInputException | SQLException ex) {
            showError(ex.getMessage());
        }
    }

    private void handleDeleteMedicine() {
        if (selectedMedicineId < 0) {
            showError("Select a medicine from the table first.");
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(
                this,
                "Permanently delete this medicine? (Blocked if batches exist; deactivate instead.)",
                "Confirm Delete",
                JOptionPane.YES_NO_OPTION
        );
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            inventoryManager.deleteMedicine(selectedMedicineId);
            clearForm();
            loadMedicines();
        } catch (AccessDeniedException | InvalidInputException | SQLException ex) {
            showError(ex.getMessage());
        }
    }

    private void clearForm() {
        selectedMedicineId = -1;
        selectedMedicineActive = true;
        codeField.setText("");
        nameField.setText("");
        strengthField.setText("");
        categoryBox.setSelectedIndex(0);
        manufacturerField.setText("");
        priceField.setText("");
        reorderField.setText("20");
        rxCheckBox.setSelected(false);
        medicineTable.clearSelection();
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Notice", JOptionPane.WARNING_MESSAGE);
    }
}
