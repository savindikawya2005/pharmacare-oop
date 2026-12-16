package pharmacy.ui;

import pharmacy.error.AccessDeniedException;
import pharmacy.error.DuplicatePrescriptionException;
import pharmacy.error.InvalidInputException;
import pharmacy.error.InvalidPrescriptionStateException;
import pharmacy.model.Customer;
import pharmacy.model.Medicine;
import pharmacy.model.Prescription;
import pharmacy.model.PrescriptionItem;
import pharmacy.prescription.CustomerManager;
import pharmacy.prescription.PrescriptionCheck;
import pharmacy.prescription.PrescriptionManager;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;

// Tab 2: Add new prescriptions, inspect details/allergies, verify, reject, dispense, and export slips.
public class PrescriptionVerifyPanel extends JPanel {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final CustomerManager customerManager;
    private final PrescriptionManager prescriptionManager;

    // Top search and filter bar
    private final JTextField searchField = new JTextField(15);
    private final JComboBox<String> statusFilterBox = new JComboBox<String>(
            new String[] { "ALL", "PENDING", "VERIFIED", "DISPENSED", "REJECTED", "EXPIRED" });
    private final JComboBox<String> typeFilterBox = new JComboBox<String>(
            new String[] { "ALL", "REGULAR", "CONTROLLED" });
    private final JLabel summaryLabel = new JLabel(" ");

    // Left table: Prescriptions list
    private final DefaultTableModel rxTableModel = new DefaultTableModel(
            new String[] { "ID", "Rx No", "Customer", "Doctor", "Type", "Expiry", "Status" }, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable rxTable = new JTable(rxTableModel);

    // Right side: Details, allergy alert, verification rule, and prescribed items
    private final JLabel allergyBanner = new JLabel("Select a prescription to review.");
    private final JLabel ruleLabel = new JLabel(" ");
    private final JTextArea detailsArea = new JTextArea(6, 30);

    private final DefaultTableModel itemsTableModel = new DefaultTableModel(
            new String[] { "Medicine", "Dosage", "Days", "Qty" }, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable itemsTable = new JTable(itemsTableModel);

    private ArrayList<Prescription> currentList = new ArrayList<Prescription>();
    private Prescription selectedPrescription = null;

    public PrescriptionVerifyPanel(CustomerManager customerManager, PrescriptionManager prescriptionManager) {
        this.customerManager = customerManager;
        this.prescriptionManager = prescriptionManager;

        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        buildLayout();
        loadPrescriptions();
    }

    private void buildLayout() {
        // Top panel
        JPanel topPanel = new JPanel(new BorderLayout(6, 6));
        JPanel filterBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        filterBar.add(new JLabel("Search:"));
        filterBar.add(searchField);
        filterBar.add(new JLabel("Status:"));
        filterBar.add(statusFilterBox);
        filterBar.add(new JLabel("Type:"));
        filterBar.add(typeFilterBox);

        JButton filterBtn = new JButton("Filter");
        JButton resetBtn = new JButton("Reset");
        JButton newRxBtn = new JButton("+ New Prescription");

        filterBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                loadPrescriptions();
            }
        });

        resetBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                searchField.setText("");
                statusFilterBox.setSelectedIndex(0);
                typeFilterBox.setSelectedIndex(0);
                loadPrescriptions();
            }
        });

        newRxBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                openNewPrescriptionDialog();
            }
        });

        filterBar.add(filterBtn);
        filterBar.add(resetBtn);
        filterBar.add(newRxBtn);

        topPanel.add(filterBar, BorderLayout.NORTH);
        topPanel.add(summaryLabel, BorderLayout.SOUTH);

        // Left table
        rxTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        rxTable.setRowHeight(24);
        rxTable.getSelectionModel().addListSelectionListener(new ListSelectionListener() {
            @Override
            public void valueChanged(ListSelectionEvent e) {
                if (!e.getValueIsAdjusting()) {
                    showSelectedPrescriptionDetails();
                }
            }
        });

        JScrollPane leftScroll = new JScrollPane(rxTable);
        leftScroll.setBorder(BorderFactory.createTitledBorder("Prescriptions"));

        // Right details panel
        JPanel rightPanel = new JPanel(new BorderLayout(8, 8));
        rightPanel.setBorder(BorderFactory.createTitledBorder("Prescription Verification & Details"));

        JPanel alertPanel = new JPanel(new GridLayout(2, 1, 4, 4));
        allergyBanner.setFont(new Font("SansSerif", Font.BOLD, 12));
        allergyBanner.setOpaque(true);
        allergyBanner.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
        allergyBanner.setBackground(new Color(240, 240, 240));
        ruleLabel.setFont(new Font("SansSerif", Font.ITALIC, 11));
        ruleLabel.setForeground(new Color(22, 90, 130));
        alertPanel.add(allergyBanner);
        alertPanel.add(ruleLabel);

        detailsArea.setEditable(false);
        detailsArea.setLineWrap(true);
        detailsArea.setWrapStyleWord(true);
        detailsArea.setFont(new Font("Monospaced", Font.PLAIN, 12));

        itemsTable.setRowHeight(22);

        JPanel centerRight = new JPanel(new GridLayout(2, 1, 6, 6));
        centerRight.add(new JScrollPane(detailsArea));
        JScrollPane itemsScroll = new JScrollPane(itemsTable);
        itemsScroll.setBorder(BorderFactory.createTitledBorder("Prescribed Medicines"));
        centerRight.add(itemsScroll);

        // Action buttons
        JPanel actionBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 4));
        JButton verifyBtn = new JButton("Verify");
        JButton rejectBtn = new JButton("Reject");
        JButton dispenseBtn = new JButton("Mark Dispensed");
        JButton exportBtn = new JButton("Export Slip");
        JButton deleteBtn = new JButton("Delete");

        verifyBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                verifySelected();
            }
        });

        rejectBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                rejectSelected();
            }
        });

        dispenseBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                markSelectedDispensed();
            }
        });

        exportBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                exportSelectedSlip();
            }
        });

        deleteBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                deleteSelected();
            }
        });

        actionBar.add(verifyBtn);
        actionBar.add(rejectBtn);
        actionBar.add(dispenseBtn);
        actionBar.add(exportBtn);
        actionBar.add(deleteBtn);

        rightPanel.add(alertPanel, BorderLayout.NORTH);
        rightPanel.add(centerRight, BorderLayout.CENTER);
        rightPanel.add(actionBar, BorderLayout.SOUTH);

        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftScroll, rightPanel);
        splitPane.setDividerLocation(510);
        splitPane.setResizeWeight(0.52);

        add(topPanel, BorderLayout.NORTH);
        add(splitPane, BorderLayout.CENTER);
    }

    public void loadPrescriptions() {
        try {
            String keyword = searchField.getText();
            String status = (String) statusFilterBox.getSelectedItem();
            String type = (String) typeFilterBox.getSelectedItem();

            currentList = prescriptionManager.findPrescriptions(keyword, status, type);
            rxTableModel.setRowCount(0);

            for (int i = 0; i < currentList.size(); i++) {
                Prescription p = currentList.get(i);
                String expiryText = p.getExpiryDate().toString();
                if (p.isExpired()) {
                    expiryText = expiryText + " (EXP)";
                }

                rxTableModel.addRow(new Object[] {
                        p.getPrescriptionId(),
                        p.getPrescriptionNo(),
                        p.getCustomerName(),
                        p.getDoctorName(),
                        p.getPrescriptionType(),
                        expiryText,
                        p.getStatus()
                });
            }

            HashMap<String, Integer> counts = prescriptionManager.countPrescriptionsByStatus();
            summaryLabel.setText("Showing " + currentList.size() + " prescription(s)   |   "
                    + "Pending: " + counts.get("PENDING")
                    + "   |   Verified: " + counts.get("VERIFIED")
                    + "   |   Dispensed: " + counts.get("DISPENSED")
                    + "   |   Rejected: " + counts.get("REJECTED"));

            clearSelectionDetails();
        } catch (AccessDeniedException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Access Denied", JOptionPane.WARNING_MESSAGE);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Database error: " + ex.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void showSelectedPrescriptionDetails() {
        int row = rxTable.getSelectedRow();
        if (row < 0 || row >= currentList.size()) {
            clearSelectionDetails();
            return;
        }

        selectedPrescription = currentList.get(row);
        Prescription p = selectedPrescription;

        // Show allergy warning clearly so the pharmacist checks safety before verifying
        String allergies = p.getCustomerAllergies();
        boolean hasAllergy = allergies != null && !allergies.trim().isEmpty()
                && !allergies.equalsIgnoreCase("None") && !allergies.equalsIgnoreCase("N/A");

        if (hasAllergy) {
            allergyBanner.setText("ALLERGY ALERT (" + p.getCustomerName() + "): " + allergies);
            allergyBanner.setBackground(new Color(255, 224, 224));
            allergyBanner.setForeground(new Color(160, 0, 0));
        } else {
            allergyBanner.setText("Customer: " + p.getCustomerName() + "  |  No known allergies recorded.");
            allergyBanner.setBackground(new Color(226, 245, 226));
            allergyBanner.setForeground(new Color(20, 100, 20));
        }

        // Polymorphism in action: calls RegularPrescription or ControlledPrescription override
        ruleLabel.setText("Rule (" + p.getPrescriptionType() + "): " + p.getVerificationRule());

        StringBuilder sb = new StringBuilder();
        sb.append("Rx No        : ").append(p.getPrescriptionNo()).append("   [Status: ").append(p.getStatus()).append("]\n");
        sb.append("Doctor       : ").append(p.getDoctorName())
                .append("  (License: ").append(p.getDoctorLicense().isEmpty() ? "N/A" : p.getDoctorLicense()).append(")\n");
        sb.append("Issue / Exp  : ").append(p.getIssueDate()).append("  to  ").append(p.getExpiryDate());
        if (p.isExpired()) {
            sb.append("  [EXPIRED]");
        }
        sb.append("\n");
        sb.append("Refill Rule  : ").append(p.isRefillAllowed() ? "Refill Allowed" : "No Refills Allowed").append("\n");
        sb.append("Diagnosis    : ").append(p.getDiagnosis().isEmpty() ? "N/A" : p.getDiagnosis()).append("\n");
        if (!p.getVerifiedBy().isEmpty()) {
            String vTime = p.getVerifiedAt() != null ? p.getVerifiedAt().format(TIME_FORMAT) : "";
            sb.append("Reviewed By  : ").append(p.getVerifiedBy()).append(" (").append(vTime).append(")\n");
            sb.append("Review Notes : ").append(p.getVerificationNotes());
        }
        detailsArea.setText(sb.toString());
        detailsArea.setCaretPosition(0);

        // Fill items table
        itemsTableModel.setRowCount(0);
        ArrayList<PrescriptionItem> items = p.getItems();
        for (int i = 0; i < items.size(); i++) {
            PrescriptionItem item = items.get(i);
            itemsTableModel.addRow(new Object[] {
                    item.getMedicineName(),
                    item.getDosage(),
                    item.getDurationDays(),
                    item.getQuantity()
            });
        }
    }

    private void clearSelectionDetails() {
        selectedPrescription = null;
        allergyBanner.setText("Select a prescription to review.");
        allergyBanner.setBackground(new Color(240, 240, 240));
        allergyBanner.setForeground(Color.DARK_GRAY);
        ruleLabel.setText(" ");
        detailsArea.setText("");
        itemsTableModel.setRowCount(0);
    }

    private void verifySelected() {
        if (selectedPrescription == null) {
            JOptionPane.showMessageDialog(this, "Please select a prescription first.",
                    "No Selection", JOptionPane.WARNING_MESSAGE);
            return;
        }

        // Extra confirmation if customer has known allergies
        String allergies = selectedPrescription.getCustomerAllergies();
        if (allergies != null && !allergies.trim().isEmpty() && !allergies.equalsIgnoreCase("None")) {
            int warn = JOptionPane.showConfirmDialog(this,
                    "WARNING: This customer has known allergies: " + allergies + "\n"
                            + "Have you checked all prescribed medicines for allergy safety?",
                    "Allergy Safety Check", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (warn != JOptionPane.YES_OPTION) {
                return;
            }
        }

        String notes = JOptionPane.showInputDialog(this,
                "Enter verification notes (optional):",
                "Verified - dosage and allergies checked");
        if (notes == null) {
            return; // User clicked Cancel
        }

        try {
            prescriptionManager.verifyPrescription(selectedPrescription.getPrescriptionId(), notes);
            JOptionPane.showMessageDialog(this, "Prescription verified successfully.",
                    "Verified", JOptionPane.INFORMATION_MESSAGE);
            loadPrescriptions();
        } catch (InvalidInputException | InvalidPrescriptionStateException | AccessDeniedException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Verification Blocked",
                    JOptionPane.WARNING_MESSAGE);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Database error: " + ex.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void rejectSelected() {
        if (selectedPrescription == null) {
            JOptionPane.showMessageDialog(this, "Please select a prescription first.",
                    "No Selection", JOptionPane.WARNING_MESSAGE);
            return;
        }

        String reason = JOptionPane.showInputDialog(this,
                "Enter reason for rejecting prescription " + selectedPrescription.getPrescriptionNo() + ":");
        if (reason == null) {
            return;
        }

        try {
            prescriptionManager.rejectPrescription(selectedPrescription.getPrescriptionId(), reason);
            JOptionPane.showMessageDialog(this, "Prescription has been rejected.",
                    "Rejected", JOptionPane.INFORMATION_MESSAGE);
            loadPrescriptions();
        } catch (InvalidInputException | InvalidPrescriptionStateException | AccessDeniedException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Cannot Reject",
                    JOptionPane.WARNING_MESSAGE);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Database error: " + ex.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void markSelectedDispensed() {
        if (selectedPrescription == null) {
            JOptionPane.showMessageDialog(this, "Please select a verified prescription first.",
                    "No Selection", JOptionPane.WARNING_MESSAGE);
            return;
        }

        int confirm = JOptionPane.showConfirmDialog(this,
                "Mark prescription " + selectedPrescription.getPrescriptionNo() + " as DISPENSED?",
                "Confirm Dispense", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            prescriptionManager.markDispensed(selectedPrescription.getPrescriptionId());
            JOptionPane.showMessageDialog(this, "Prescription marked as DISPENSED.",
                    "Dispensed", JOptionPane.INFORMATION_MESSAGE);
            loadPrescriptions();
        } catch (InvalidPrescriptionStateException | AccessDeniedException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Cannot Dispense",
                    JOptionPane.WARNING_MESSAGE);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Database error: " + ex.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void exportSelectedSlip() {
        if (selectedPrescription == null) {
            JOptionPane.showMessageDialog(this, "Please select a prescription to export.",
                    "No Selection", JOptionPane.WARNING_MESSAGE);
            return;
        }
        try {
            String path = prescriptionManager.exportPrescriptionSlip(selectedPrescription.getPrescriptionId());
            JOptionPane.showMessageDialog(this, "Prescription slip exported to:\n" + path,
                    "Export Complete", JOptionPane.INFORMATION_MESSAGE);
        } catch (InvalidInputException | AccessDeniedException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Export Failed",
                    JOptionPane.WARNING_MESSAGE);
        } catch (SQLException | IOException ex) {
            JOptionPane.showMessageDialog(this, "Error exporting file: " + ex.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void deleteSelected() {
        if (selectedPrescription == null) {
            JOptionPane.showMessageDialog(this, "Please select a prescription to delete.",
                    "No Selection", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(this,
                "Delete prescription " + selectedPrescription.getPrescriptionNo() + "?\n"
                        + "(Only PENDING or REJECTED prescriptions can be deleted.)",
                "Confirm Delete", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            prescriptionManager.deletePrescription(selectedPrescription.getPrescriptionId());
            JOptionPane.showMessageDialog(this, "Prescription deleted.", "Deleted",
                    JOptionPane.INFORMATION_MESSAGE);
            loadPrescriptions();
        } catch (InvalidPrescriptionStateException | AccessDeniedException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Cannot Delete",
                    JOptionPane.WARNING_MESSAGE);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Database error: " + ex.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    // Opens a clean pop-up dialog to enter a new prescription with multiple medicine items
    private void openNewPrescriptionDialog() {
        try {
            ArrayList<Customer> activeCustomers = customerManager.findCustomers("", "ACTIVE");
            ArrayList<Medicine> activeMedicines = prescriptionManager.getActiveMedicines();

            if (activeCustomers.isEmpty()) {
                JOptionPane.showMessageDialog(this,
                        "No active customers found. Please add a customer first in Tab 1.",
                        "No Customers", JOptionPane.WARNING_MESSAGE);
                return;
            }
            if (activeMedicines.isEmpty()) {
                JOptionPane.showMessageDialog(this,
                        "No active medicines found in the database.",
                        "No Medicines", JOptionPane.WARNING_MESSAGE);
                return;
            }

            Window parentWindow = SwingUtilities.getWindowAncestor(this);
            final JDialog dialog = new JDialog(parentWindow, "Add New Prescription",
                    JDialog.ModalityType.APPLICATION_MODAL);
            dialog.setSize(680, 520);
            dialog.setLocationRelativeTo(this);

            JPanel root = new JPanel(new BorderLayout(10, 10));
            root.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));

            // Header fields
            JPanel headerPanel = new JPanel(new GridLayout(4, 4, 8, 8));
            headerPanel.setBorder(BorderFactory.createTitledBorder("Prescription Details"));

            final JTextField rxNoField = new JTextField(prescriptionManager.generateNextPrescriptionNo());
            final JComboBox<Customer> customerBox = new JComboBox<Customer>();
            for (int i = 0; i < activeCustomers.size(); i++) {
                customerBox.addItem(activeCustomers.get(i));
            }

            final JComboBox<String> typeBox = new JComboBox<String>(new String[] { "REGULAR", "CONTROLLED" });
            final JTextField doctorField = new JTextField();
            final JTextField licenseField = new JTextField();
            final JTextField issueField = new JTextField(LocalDate.now().toString());
            final JTextField expiryField = new JTextField(LocalDate.now().plusDays(30).toString());
            final JTextField diagnosisField = new JTextField();

            headerPanel.add(new JLabel("Rx No *:"));
            headerPanel.add(rxNoField);
            headerPanel.add(new JLabel("Customer *:"));
            headerPanel.add(customerBox);

            headerPanel.add(new JLabel("Type *:"));
            headerPanel.add(typeBox);
            headerPanel.add(new JLabel("Doctor Name *:"));
            headerPanel.add(doctorField);

            headerPanel.add(new JLabel("Doctor SLMC:"));
            headerPanel.add(licenseField);
            headerPanel.add(new JLabel("Issue Date *:"));
            headerPanel.add(issueField);

            headerPanel.add(new JLabel("Expiry Date *:"));
            headerPanel.add(expiryField);
            headerPanel.add(new JLabel("Diagnosis:"));
            headerPanel.add(diagnosisField);

            // Center: Add medicine items
            JPanel itemsPanel = new JPanel(new BorderLayout(6, 6));
            itemsPanel.setBorder(BorderFactory.createTitledBorder("Prescribed Medicines"));

            JPanel addItemForm = new JPanel(new GridLayout(2, 4, 6, 6));
            final JComboBox<Medicine> medBox = new JComboBox<Medicine>();
            for (int i = 0; i < activeMedicines.size(); i++) {
                medBox.addItem(activeMedicines.get(i));
            }
            final JTextField dosageField = new JTextField("1 tab twice daily");
            final JTextField daysField = new JTextField("5");
            final JTextField qtyField = new JTextField("10");

            addItemForm.add(new JLabel("Medicine:"));
            addItemForm.add(medBox);
            addItemForm.add(new JLabel("Dosage:"));
            addItemForm.add(dosageField);
            addItemForm.add(new JLabel("Duration (Days):"));
            addItemForm.add(daysField);
            addItemForm.add(new JLabel("Quantity:"));
            addItemForm.add(qtyField);

            final ArrayList<PrescriptionItem> addedItems = new ArrayList<PrescriptionItem>();
            final DefaultTableModel addedModel = new DefaultTableModel(
                    new String[] { "Medicine", "Dosage", "Days", "Qty" }, 0) {
                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }
            };
            final JTable addedTable = new JTable(addedModel);
            addedTable.setRowHeight(22);

            JPanel itemButtons = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
            JButton addItemBtn = new JButton("Add Medicine to List");
            JButton removeItemBtn = new JButton("Remove Selected");

            addItemBtn.addActionListener(new ActionListener() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    try {
                        Medicine med = (Medicine) medBox.getSelectedItem();
                        String dosage = PrescriptionCheck.checkDosage(dosageField.getText());
                        int days = PrescriptionCheck.checkPositiveNumber(daysField.getText(), "Duration (Days)");
                        int qty = PrescriptionCheck.checkPositiveNumber(qtyField.getText(), "Quantity");

                        String medDisplay = med.getName() + " (" + med.getStrength() + ")";
                        PrescriptionItem item = new PrescriptionItem(
                                med.getMedicineId(), medDisplay, dosage, days, qty);
                        addedItems.add(item);

                        addedModel.addRow(new Object[] { medDisplay, dosage, days, qty });
                    } catch (InvalidInputException ex) {
                        JOptionPane.showMessageDialog(dialog, ex.getMessage(),
                                "Invalid Item", JOptionPane.WARNING_MESSAGE);
                    }
                }
            });

            removeItemBtn.addActionListener(new ActionListener() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    int row = addedTable.getSelectedRow();
                    if (row >= 0 && row < addedItems.size()) {
                        addedItems.remove(row);
                        addedModel.removeRow(row);
                    }
                }
            });

            itemButtons.add(addItemBtn);
            itemButtons.add(removeItemBtn);

            JPanel itemTop = new JPanel(new BorderLayout(4, 4));
            itemTop.add(addItemForm, BorderLayout.CENTER);
            itemTop.add(itemButtons, BorderLayout.SOUTH);

            itemsPanel.add(itemTop, BorderLayout.NORTH);
            itemsPanel.add(new JScrollPane(addedTable), BorderLayout.CENTER);

            // Bottom Save / Cancel buttons
            JPanel bottomButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
            JButton saveBtn = new JButton("Save Prescription");
            JButton cancelBtn = new JButton("Cancel");

            saveBtn.addActionListener(new ActionListener() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    try {
                        Customer chosenCustomer = (Customer) customerBox.getSelectedItem();
                        String chosenType = (String) typeBox.getSelectedItem();

                        prescriptionManager.addPrescription(
                                rxNoField.getText(),
                                chosenCustomer.getCustomerId(),
                                doctorField.getText(),
                                licenseField.getText(),
                                chosenType,
                                issueField.getText(),
                                expiryField.getText(),
                                diagnosisField.getText(),
                                addedItems
                        );
                        JOptionPane.showMessageDialog(dialog,
                                "Prescription saved with status PENDING.",
                                "Saved", JOptionPane.INFORMATION_MESSAGE);
                        dialog.dispose();
                        loadPrescriptions();
                    } catch (InvalidInputException | DuplicatePrescriptionException | AccessDeniedException ex) {
                        JOptionPane.showMessageDialog(dialog, ex.getMessage(),
                                "Validation Error", JOptionPane.WARNING_MESSAGE);
                    } catch (SQLException ex) {
                        JOptionPane.showMessageDialog(dialog, "Database error: " + ex.getMessage(),
                                "Database Error", JOptionPane.ERROR_MESSAGE);
                    }
                }
            });

            cancelBtn.addActionListener(new ActionListener() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    dialog.dispose();
                }
            });

            bottomButtons.add(saveBtn);
            bottomButtons.add(cancelBtn);

            root.add(headerPanel, BorderLayout.NORTH);
            root.add(itemsPanel, BorderLayout.CENTER);
            root.add(bottomButtons, BorderLayout.SOUTH);

            dialog.add(root);
            dialog.setVisible(true);
        } catch (AccessDeniedException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Access Denied", JOptionPane.WARNING_MESSAGE);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Database error: " + ex.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}
