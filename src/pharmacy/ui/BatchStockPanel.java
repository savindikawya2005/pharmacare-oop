package pharmacy.ui;

import pharmacy.auth.Session;
import pharmacy.error.AccessDeniedException;
import pharmacy.error.DuplicateMedicineException;
import pharmacy.error.InsufficientStockException;
import pharmacy.error.InvalidInputException;
import pharmacy.inventory.InventoryManager;
import pharmacy.model.Medicine;
import pharmacy.model.MedicineBatch;
import pharmacy.model.StockAdjustment;
import pharmacy.model.User;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;

// Panel for managing medicine batches and performing controlled stock adjustments.
public class BatchStockPanel extends JPanel {

    private static final int NEAR_EXPIRY_DAYS = 30;
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final InventoryManager inventoryManager;
    private final Runnable onDataChanged;
    private final boolean canEdit;

    // Filter controls
    private final JComboBox<MedicineItem> medicineFilterBox = new JComboBox<>();
    private final JComboBox<String> statusFilterBox = new JComboBox<>(
            new String[] { "ALL", "VALID", "EXPIRING_SOON", "EXPIRED", "INACTIVE" });
    private final JLabel summaryLabel = new JLabel(" ");

    // Batch table
    private final DefaultTableModel tableModel = new DefaultTableModel(
            new String[] { "Batch ID", "Medicine", "Batch No", "Expiry Date", "Days Left", "Qty", "Received", "Status" },
            0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable batchTable = new JTable(tableModel);

    // Batch add/edit form
    private final JComboBox<MedicineItem> formMedicineBox = new JComboBox<>();
    private final JTextField batchNoField = new JTextField();
    private final JTextField expiryDateField = new JTextField();
    private final JTextField initialQtyField = new JTextField();
    private final JCheckBox activeCheckBox = new JCheckBox("Active", true);

    // Controlled stock adjustment form
    private final JLabel selectedBatchLabel = new JLabel("None selected");
    private final JTextField adjustQtyField = new JTextField();
    private final JTextField adjustReasonField = new JTextField();

    private final JButton addBatchButton = new JButton("Add Batch");
    private final JButton updateBatchButton = new JButton("Update Batch");
    private final JButton adjustStockButton = new JButton("Apply Adjustment");

    private int selectedBatchId = -1;
    private boolean updatingCombos = false;

    public BatchStockPanel(InventoryManager inventoryManager, Runnable onDataChanged) {
        this.inventoryManager = inventoryManager;
        this.onDataChanged = onDataChanged;

        User user = Session.getCurrentUser();
        this.canEdit = user != null
                && ("ADMIN".equalsIgnoreCase(user.getRole()) || "PHARMACIST".equalsIgnoreCase(user.getRole()));

        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        buildLayout();
        applyRolePermissions();
    }

    private void buildLayout() {
        // Top filter bar
        JPanel topPanel = new JPanel(new BorderLayout(4, 4));
        JPanel filterBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        filterBar.add(new JLabel("Medicine:"));
        filterBar.add(medicineFilterBox);
        filterBar.add(new JLabel("Batch Status:"));
        filterBar.add(statusFilterBox);

        JButton filterButton = new JButton("Filter");
        JButton resetButton = new JButton("Reset");
        JButton historyButton = new JButton("Adjustment History");

        filterButton.addActionListener(e -> loadBatches());
        resetButton.addActionListener(e -> {
            if (medicineFilterBox.getItemCount() > 0) {
                medicineFilterBox.setSelectedIndex(0);
            }
            statusFilterBox.setSelectedIndex(0);
            loadBatches();
        });
        historyButton.addActionListener(e -> showAdjustmentHistoryDialog());

        filterBar.add(filterButton);
        filterBar.add(resetButton);
        filterBar.add(historyButton);

        topPanel.add(filterBar, BorderLayout.NORTH);
        topPanel.add(summaryLabel, BorderLayout.SOUTH);

        // Center table
        batchTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        batchTable.setRowHeight(24);
        batchTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                fillFromSelectedRow();
            }
        });

        // Bottom forms: left = batch details, right = controlled stock adjustment
        JPanel bottomPanel = new JPanel(new GridLayout(1, 2, 12, 8));

        // Left: Batch details
        JPanel batchFormPanel = new JPanel(new BorderLayout(6, 6));
        batchFormPanel.setBorder(BorderFactory.createTitledBorder("Batch Record (Add / Edit Expiry & Status)"));

        JPanel batchFields = new JPanel(new GridLayout(5, 2, 6, 6));
        batchFields.add(new JLabel("Medicine:"));
        batchFields.add(formMedicineBox);
        batchFields.add(new JLabel("Batch No:"));
        batchFields.add(batchNoField);
        batchFields.add(new JLabel("Expiry Date (yyyy-MM-dd):"));
        batchFields.add(expiryDateField);
        batchFields.add(new JLabel("Initial Quantity (on Add):"));
        batchFields.add(initialQtyField);
        batchFields.add(new JLabel("Batch Status:"));
        batchFields.add(activeCheckBox);

        JPanel batchButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 2));
        JButton clearBatchButton = new JButton("Clear");
        addBatchButton.addActionListener(e -> handleAddBatch());
        updateBatchButton.addActionListener(e -> handleUpdateBatch());
        clearBatchButton.addActionListener(e -> clearForms());
        batchButtons.add(addBatchButton);
        batchButtons.add(updateBatchButton);
        batchButtons.add(clearBatchButton);

        batchFormPanel.add(batchFields, BorderLayout.CENTER);
        batchFormPanel.add(batchButtons, BorderLayout.SOUTH);

        // Right: Controlled Stock Adjustment
        JPanel adjustPanel = new JPanel(new BorderLayout(6, 6));
        adjustPanel.setBorder(BorderFactory.createTitledBorder("Controlled Stock Adjustment (Audit Logged)"));

        JPanel adjustFields = new JPanel(new GridLayout(4, 2, 6, 6));
        adjustFields.add(new JLabel("Selected Batch:"));
        adjustFields.add(selectedBatchLabel);
        adjustFields.add(new JLabel("Quantity Change (+/-):"));
        adjustFields.add(adjustQtyField);
        adjustFields.add(new JLabel("Adjustment Reason:"));
        adjustFields.add(adjustReasonField);
        adjustFields.add(new JLabel("Note:"));
        adjustFields.add(new JLabel("Positive adds stock; negative removes stock."));

        JPanel adjustButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 2));
        adjustStockButton.addActionListener(e -> handleAdjustStock());
        adjustButtons.add(adjustStockButton);

        adjustPanel.add(adjustFields, BorderLayout.CENTER);
        adjustPanel.add(adjustButtons, BorderLayout.SOUTH);

        bottomPanel.add(batchFormPanel);
        bottomPanel.add(adjustPanel);

        add(topPanel, BorderLayout.NORTH);
        add(new JScrollPane(batchTable), BorderLayout.CENTER);
        add(bottomPanel, BorderLayout.SOUTH);
    }

    private void applyRolePermissions() {
        formMedicineBox.setEnabled(canEdit);
        batchNoField.setEditable(canEdit);
        expiryDateField.setEditable(canEdit);
        initialQtyField.setEditable(canEdit);
        activeCheckBox.setEnabled(canEdit);
        adjustQtyField.setEditable(canEdit);
        adjustReasonField.setEditable(canEdit);
        addBatchButton.setEnabled(canEdit);
        updateBatchButton.setEnabled(canEdit);
        adjustStockButton.setEnabled(canEdit);
    }

    public void reloadData(Integer focusMedicineId) {
        loadMedicineChoices(focusMedicineId);
        loadBatches();
    }

    private void loadMedicineChoices(Integer focusMedicineId) {
        updatingCombos = true;
        try {
            ArrayList<Medicine> medicines = inventoryManager.getAllMedicines();

            MedicineItem currentFilter = (MedicineItem) medicineFilterBox.getSelectedItem();
            int keepFilterId = focusMedicineId != null ? focusMedicineId
                    : (currentFilter != null ? currentFilter.medicineId : 0);

            medicineFilterBox.removeAllItems();
            medicineFilterBox.addItem(new MedicineItem(0, "All Medicines"));

            formMedicineBox.removeAllItems();
            for (Medicine med : medicines) {
                String label = med.getMedicineCode() + " - " + med.getName() + " (" + med.getStrength() + ")";
                MedicineItem item = new MedicineItem(med.getMedicineId(), label);
                medicineFilterBox.addItem(item);
                if (med.isActive()) {
                    formMedicineBox.addItem(item);
                }
            }

            selectMedicineInCombo(medicineFilterBox, keepFilterId);
            if (focusMedicineId != null && focusMedicineId > 0) {
                selectMedicineInCombo(formMedicineBox, focusMedicineId);
            }
        } catch (AccessDeniedException | SQLException ex) {
            showError(ex.getMessage());
        } finally {
            updatingCombos = false;
        }
    }

    private void selectMedicineInCombo(JComboBox<MedicineItem> combo, int medicineId) {
        for (int i = 0; i < combo.getItemCount(); i++) {
            if (combo.getItemAt(i).medicineId == medicineId) {
                combo.setSelectedIndex(i);
                return;
            }
        }
    }

    public void loadBatches() {
        if (updatingCombos) {
            return;
        }
        try {
            MedicineItem selected = (MedicineItem) medicineFilterBox.getSelectedItem();
            Integer medId = selected != null && selected.medicineId > 0 ? selected.medicineId : null;
            String filter = (String) statusFilterBox.getSelectedItem();

            ArrayList<MedicineBatch> list = inventoryManager.getBatchesFiltered(medId, filter, NEAR_EXPIRY_DAYS);
            tableModel.setRowCount(0);

            int expiredCount = 0;
            int expiringSoonCount = 0;
            int totalUnits = 0;

            for (MedicineBatch batch : list) {
                long daysLeft = batch.daysUntilExpiry();
                String daysText = batch.isExpired() ? "Expired (" + Math.abs(daysLeft) + "d ago)"
                        : daysLeft + " days";

                if (batch.isActive() && batch.isExpired() && batch.getQuantity() > 0) {
                    expiredCount++;
                } else if (batch.isActive() && batch.isExpiringSoon(NEAR_EXPIRY_DAYS) && batch.getQuantity() > 0) {
                    expiringSoonCount++;
                }
                if (batch.isSaleable()) {
                    totalUnits += batch.getQuantity();
                }

                tableModel.addRow(new Object[] {
                        batch.getBatchId(),
                        batch.getMedicineCode() + " - " + batch.getMedicineName(),
                        batch.getBatchNo(),
                        batch.getExpiryDate().toString(),
                        daysText,
                        batch.getQuantity(),
                        batch.getReceivedDate().toString(),
                        batch.getStatusText(NEAR_EXPIRY_DAYS)
                });
            }

            summaryLabel.setText(String.format(
                    "Showing %d batch(es)  |  Saleable units: %d  |  Expiring within %dd: %d  |  Expired w/ stock: %d",
                    list.size(), totalUnits, NEAR_EXPIRY_DAYS, expiringSoonCount, expiredCount
            ));
        } catch (AccessDeniedException | SQLException ex) {
            showError(ex.getMessage());
        }
    }

    private void fillFromSelectedRow() {
        int row = batchTable.getSelectedRow();
        if (row < 0) {
            return;
        }
        selectedBatchId = (int) tableModel.getValueAt(row, 0);
        String medText = (String) tableModel.getValueAt(row, 1);
        String batchNo = (String) tableModel.getValueAt(row, 2);
        String expiry = (String) tableModel.getValueAt(row, 3);
        int qty = (int) tableModel.getValueAt(row, 5);
        String status = (String) tableModel.getValueAt(row, 7);

        batchNoField.setText(batchNo);
        expiryDateField.setText(expiry);
        initialQtyField.setText(String.valueOf(qty));
        initialQtyField.setEnabled(false);
        activeCheckBox.setSelected(!"Inactive".equalsIgnoreCase(status));
        selectedBatchLabel.setText("#" + selectedBatchId + " | " + batchNo + " (Qty: " + qty + ")");

        // Sync medicine combo to match selected row
        String codePrefix = medText.split(" - ")[0];
        for (int i = 0; i < formMedicineBox.getItemCount(); i++) {
            if (formMedicineBox.getItemAt(i).label.startsWith(codePrefix + " - ")) {
                formMedicineBox.setSelectedIndex(i);
                break;
            }
        }
    }

    private void handleAddBatch() {
        MedicineItem med = (MedicineItem) formMedicineBox.getSelectedItem();
        if (med == null || med.medicineId <= 0) {
            showError("Select an active medicine first.");
            return;
        }

        // Warn politely if someone enters an already-past expiry date
        try {
            LocalDate parsed = LocalDate.parse(expiryDateField.getText().trim());
            if (parsed.isBefore(LocalDate.now())) {
                int confirm = JOptionPane.showConfirmDialog(
                        this,
                        "That expiry date is already in the past. It will be excluded from saleable stock.\nAdd anyway?",
                        "Past Expiry Date",
                        JOptionPane.YES_NO_OPTION
                );
                if (confirm != JOptionPane.YES_OPTION) {
                    return;
                }
            }
        } catch (Exception ignored) {
            // InventoryManager will validate and show the exact format error
        }

        try {
            inventoryManager.addBatch(
                    med.medicineId,
                    batchNoField.getText(),
                    expiryDateField.getText(),
                    initialQtyField.getText()
            );
            JOptionPane.showMessageDialog(this, "Batch added successfully.");
            clearForms();
            loadBatches();
            if (onDataChanged != null) {
                onDataChanged.run();
            }
        } catch (AccessDeniedException | InvalidInputException | DuplicateMedicineException | SQLException ex) {
            showError(ex.getMessage());
        }
    }

    private void handleUpdateBatch() {
        if (selectedBatchId < 0) {
            showError("Select a batch row from the table first.");
            return;
        }
        try {
            inventoryManager.updateBatchDetails(
                    selectedBatchId,
                    batchNoField.getText(),
                    expiryDateField.getText(),
                    activeCheckBox.isSelected()
            );
            JOptionPane.showMessageDialog(this, "Batch updated successfully.");
            clearForms();
            loadBatches();
            if (onDataChanged != null) {
                onDataChanged.run();
            }
        } catch (AccessDeniedException | InvalidInputException | DuplicateMedicineException | SQLException ex) {
            showError(ex.getMessage());
        }
    }

    private void handleAdjustStock() {
        if (selectedBatchId < 0) {
            showError("Select a batch from the table first.");
            return;
        }
        try {
            inventoryManager.adjustBatchStock(
                    selectedBatchId,
                    adjustQtyField.getText(),
                    adjustReasonField.getText()
            );
            JOptionPane.showMessageDialog(this, "Stock adjusted and recorded in audit log.");
            clearForms();
            loadBatches();
            if (onDataChanged != null) {
                onDataChanged.run();
            }
        } catch (AccessDeniedException | InvalidInputException | InsufficientStockException | SQLException ex) {
            showError(ex.getMessage());
        }
    }

    private void showAdjustmentHistoryDialog() {
        try {
            ArrayList<StockAdjustment> history = inventoryManager.getRecentAdjustments();
            DefaultTableModel model = new DefaultTableModel(
                    new String[] { "ID", "Date & Time", "Medicine", "Batch No", "Change", "Reason", "Staff" }, 0) {
                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }
            };

            for (StockAdjustment adj : history) {
                String changeText = adj.getQuantityChange() > 0
                        ? "+" + adj.getQuantityChange()
                        : String.valueOf(adj.getQuantityChange());
                model.addRow(new Object[] {
                        adj.getAdjustmentId(),
                        adj.getAdjustedAt().format(TIME_FORMAT),
                        adj.getMedicineName(),
                        adj.getBatchNo(),
                        changeText,
                        adj.getReason(),
                        adj.getAdjustedBy()
                });
            }

            JTable table = new JTable(model);
            table.setRowHeight(22);

            JDialog dialog = new JDialog(
                    SwingUtilities.getWindowAncestor(this),
                    "Stock Adjustment Audit Log",
                    JDialog.ModalityType.APPLICATION_MODAL
            );
            dialog.setSize(760, 380);
            dialog.setLocationRelativeTo(this);
            dialog.add(new JScrollPane(table));
            dialog.setVisible(true);
        } catch (AccessDeniedException | SQLException ex) {
            showError(ex.getMessage());
        }
    }

    private void clearForms() {
        selectedBatchId = -1;
        batchNoField.setText("");
        expiryDateField.setText("");
        initialQtyField.setText("");
        initialQtyField.setEnabled(canEdit);
        activeCheckBox.setSelected(true);
        selectedBatchLabel.setText("None selected");
        adjustQtyField.setText("");
        adjustReasonField.setText("");
        batchTable.clearSelection();
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Notice", JOptionPane.WARNING_MESSAGE);
    }

    private static class MedicineItem {
        final int medicineId;
        final String label;

        MedicineItem(int medicineId, String label) {
            this.medicineId = medicineId;
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }
}
