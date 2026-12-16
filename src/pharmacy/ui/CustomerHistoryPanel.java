package pharmacy.ui;

import pharmacy.error.AccessDeniedException;
import pharmacy.error.InvalidInputException;
import pharmacy.model.Customer;
import pharmacy.model.Prescription;
import pharmacy.model.PrescriptionItem;
import pharmacy.prescription.CustomerManager;
import pharmacy.prescription.PrescriptionManager;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;

// Tab 3: Displays a selected customer's profile, allergy info, full prescription history, and lets user export it.
public class CustomerHistoryPanel extends JPanel {

    private final CustomerManager customerManager;
    private final PrescriptionManager prescriptionManager;

    private final JComboBox<Customer> customerBox = new JComboBox<Customer>();
    private final JLabel profileLabel = new JLabel("Select a customer to view prescription history.");
    private final JLabel allergyLabel = new JLabel(" ");
    private final JLabel statsLabel = new JLabel(" ");

    // Top table: Customer's prescriptions
    private final DefaultTableModel rxHistoryModel = new DefaultTableModel(
            new String[] { "Rx No", "Type", "Doctor", "Issue Date", "Expiry Date", "Diagnosis", "Status", "Verified By" }, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable rxHistoryTable = new JTable(rxHistoryModel);

    // Bottom table: Medicines in the selected prescription
    private final DefaultTableModel medHistoryModel = new DefaultTableModel(
            new String[] { "Medicine", "Dosage Instructions", "Duration (Days)", "Quantity" }, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable medHistoryTable = new JTable(medHistoryModel);

    private ArrayList<Prescription> customerPrescriptions = new ArrayList<Prescription>();

    public CustomerHistoryPanel(CustomerManager customerManager, PrescriptionManager prescriptionManager) {
        this.customerManager = customerManager;
        this.prescriptionManager = prescriptionManager;

        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        buildLayout();
        reloadCustomers();
    }

    private void buildLayout() {
        // Top customer chooser + export button
        JPanel topPanel = new JPanel(new BorderLayout(6, 6));
        JPanel selectorBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        selectorBar.add(new JLabel("Select Customer:"));
        selectorBar.add(customerBox);

        JButton viewBtn = new JButton("Load History");
        JButton refreshBtn = new JButton("Refresh List");
        JButton exportBtn = new JButton("Export History (.txt)");

        viewBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                loadSelectedCustomerHistory();
            }
        });

        refreshBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                reloadCustomers();
            }
        });

        exportBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                exportHistory();
            }
        });

        customerBox.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                loadSelectedCustomerHistory();
            }
        });

        selectorBar.add(viewBtn);
        selectorBar.add(refreshBtn);
        selectorBar.add(exportBtn);

        // Customer summary card
        JPanel infoPanel = new JPanel(new GridLayout(2, 1, 4, 4));
        infoPanel.setBorder(BorderFactory.createTitledBorder("Customer Summary"));
        profileLabel.setFont(new Font("SansSerif", Font.PLAIN, 12));
        allergyLabel.setFont(new Font("SansSerif", Font.BOLD, 12));
        allergyLabel.setOpaque(true);
        allergyLabel.setBorder(BorderFactory.createEmptyBorder(3, 6, 3, 6));
        infoPanel.add(profileLabel);
        infoPanel.add(allergyLabel);

        topPanel.add(selectorBar, BorderLayout.NORTH);
        topPanel.add(infoPanel, BorderLayout.SOUTH);

        // Center split pane: Prescriptions on top, items on bottom
        rxHistoryTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        rxHistoryTable.setRowHeight(24);
        rxHistoryTable.getSelectionModel().addListSelectionListener(new ListSelectionListener() {
            @Override
            public void valueChanged(ListSelectionEvent e) {
                if (!e.getValueIsAdjusting()) {
                    loadSelectedPrescriptionMedicines();
                }
            }
        });

        medHistoryTable.setRowHeight(22);

        JScrollPane topScroll = new JScrollPane(rxHistoryTable);
        topScroll.setBorder(BorderFactory.createTitledBorder("Prescription History (click a row to see medicines)"));

        JScrollPane bottomScroll = new JScrollPane(medHistoryTable);
        bottomScroll.setBorder(BorderFactory.createTitledBorder("Prescribed Medicines in Selected Prescription"));

        JSplitPane splitPane = new JSplitPane(JSplitPane.VERTICAL_SPLIT, topScroll, bottomScroll);
        splitPane.setDividerLocation(240);
        splitPane.setResizeWeight(0.6);

        // Bottom stats bar
        statsLabel.setFont(new Font("SansSerif", Font.BOLD, 12));
        statsLabel.setBorder(BorderFactory.createEmptyBorder(4, 2, 2, 2));

        add(topPanel, BorderLayout.NORTH);
        add(splitPane, BorderLayout.CENTER);
        add(statsLabel, BorderLayout.SOUTH);
    }

    // Refreshes the customer dropdown from the database
    public void reloadCustomers() {
        try {
            Customer previous = (Customer) customerBox.getSelectedItem();
            int prevId = (previous != null) ? previous.getCustomerId() : -1;

            ArrayList<Customer> customers = customerManager.getAllCustomers();
            customerBox.removeAllItems();

            int selectIndex = 0;
            for (int i = 0; i < customers.size(); i++) {
                Customer c = customers.get(i);
                customerBox.addItem(c);
                if (c.getCustomerId() == prevId) {
                    selectIndex = i;
                }
            }

            if (customers.size() > 0) {
                customerBox.setSelectedIndex(selectIndex);
                loadSelectedCustomerHistory();
            } else {
                profileLabel.setText("No customers registered yet.");
                allergyLabel.setText(" ");
                rxHistoryModel.setRowCount(0);
                medHistoryModel.setRowCount(0);
                statsLabel.setText(" ");
            }
        } catch (AccessDeniedException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Access Denied", JOptionPane.WARNING_MESSAGE);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Database error: " + ex.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void loadSelectedCustomerHistory() {
        Customer selected = (Customer) customerBox.getSelectedItem();
        if (selected == null) {
            return;
        }

        // Update customer summary labels
        String agePart = selected.getAge() >= 0 ? (selected.getAge() + " yrs") : "N/A";
        String statusPart = selected.isActive() ? "Active" : "Inactive";
        profileLabel.setText("Name: " + selected.getFullName()
                + "   |   Phone: " + selected.getPhone()
                + "   |   NIC: " + selected.getNic()
                + "   |   Age: " + agePart
                + "   |   Status: " + statusPart);

        if (selected.hasAllergies()) {
            allergyLabel.setText("ALLERGIES: " + selected.getAllergies()
                    + (selected.getNotes().isEmpty() ? "" : "   |   Notes: " + selected.getNotes()));
            allergyLabel.setBackground(new Color(255, 224, 224));
            allergyLabel.setForeground(new Color(160, 0, 0));
        } else {
            allergyLabel.setText("No known allergies"
                    + (selected.getNotes().isEmpty() ? "" : "   |   Notes: " + selected.getNotes()));
            allergyLabel.setBackground(new Color(226, 245, 226));
            allergyLabel.setForeground(new Color(20, 100, 20));
        }

        try {
            customerPrescriptions = prescriptionManager.getPrescriptionsByCustomer(selected.getCustomerId());
            rxHistoryModel.setRowCount(0);
            medHistoryModel.setRowCount(0);

            int pending = 0;
            int verified = 0;
            int dispensed = 0;
            int rejected = 0;

            for (int i = 0; i < customerPrescriptions.size(); i++) {
                Prescription p = customerPrescriptions.get(i);
                rxHistoryModel.addRow(new Object[] {
                        p.getPrescriptionNo(),
                        p.getPrescriptionType(),
                        p.getDoctorName(),
                        p.getIssueDate(),
                        p.getExpiryDate(),
                        p.getDiagnosis(),
                        p.getStatus(),
                        p.getVerifiedBy().isEmpty() ? "-" : p.getVerifiedBy()
                });

                if ("PENDING".equalsIgnoreCase(p.getStatus())) {
                    pending++;
                } else if ("VERIFIED".equalsIgnoreCase(p.getStatus())) {
                    verified++;
                } else if ("DISPENSED".equalsIgnoreCase(p.getStatus())) {
                    dispensed++;
                } else if ("REJECTED".equalsIgnoreCase(p.getStatus())) {
                    rejected++;
                }
            }

            statsLabel.setText("Total Prescriptions: " + customerPrescriptions.size()
                    + "   |   Pending: " + pending
                    + "   |   Verified: " + verified
                    + "   |   Dispensed: " + dispensed
                    + "   |   Rejected: " + rejected);

            if (customerPrescriptions.size() > 0) {
                rxHistoryTable.setRowSelectionInterval(0, 0);
            }
        } catch (AccessDeniedException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Access Denied", JOptionPane.WARNING_MESSAGE);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Database error: " + ex.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void loadSelectedPrescriptionMedicines() {
        int row = rxHistoryTable.getSelectedRow();
        medHistoryModel.setRowCount(0);
        if (row < 0 || row >= customerPrescriptions.size()) {
            return;
        }
        Prescription p = customerPrescriptions.get(row);
        ArrayList<PrescriptionItem> items = p.getItems();
        for (int i = 0; i < items.size(); i++) {
            PrescriptionItem item = items.get(i);
            medHistoryModel.addRow(new Object[] {
                    item.getMedicineName(),
                    item.getDosage(),
                    item.getDurationDays(),
                    item.getQuantity()
            });
        }
    }

    private void exportHistory() {
        Customer selected = (Customer) customerBox.getSelectedItem();
        if (selected == null) {
            JOptionPane.showMessageDialog(this, "Please select a customer first.",
                    "No Customer", JOptionPane.WARNING_MESSAGE);
            return;
        }
        try {
            String path = prescriptionManager.exportCustomerHistory(selected);
            JOptionPane.showMessageDialog(this, "Customer history exported to:\n" + path,
                    "Export Successful", JOptionPane.INFORMATION_MESSAGE);
        } catch (InvalidInputException | AccessDeniedException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Cannot Export", JOptionPane.WARNING_MESSAGE);
        } catch (SQLException | IOException ex) {
            JOptionPane.showMessageDialog(this, "Error exporting history: " + ex.getMessage(),
                    "Export Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}
