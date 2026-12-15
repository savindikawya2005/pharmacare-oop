package pharmacy.ui;

import pharmacy.error.AccessDeniedException;
import pharmacy.inventory.InventoryManager;
import pharmacy.model.StockAlert;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.io.File;
import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;

// Panel showing low-stock warnings, expired batches, and near-expiry alerts.
public class StockAlertPanel extends JPanel {

    private final InventoryManager inventoryManager;

    private final JComboBox<String> alertTypeBox = new JComboBox<>(
            new String[] { "ALL", "LOW_STOCK", "EXPIRING_SOON", "EXPIRED" });
    private final JComboBox<Integer> warningDaysBox = new JComboBox<>(new Integer[] { 14, 30, 60, 90 });
    private final JLabel summaryLabel = new JLabel(" ");

    private final DefaultTableModel tableModel = new DefaultTableModel(
            new String[] { "Severity", "Alert Type", "Medicine", "Details" }, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable alertTable = new JTable(tableModel);
    private ArrayList<StockAlert> visibleAlerts = new ArrayList<>();

    public StockAlertPanel(InventoryManager inventoryManager) {
        this.inventoryManager = inventoryManager;
        warningDaysBox.setSelectedItem(30);

        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        buildLayout();
    }

    private void buildLayout() {
        JPanel topPanel = new JPanel(new BorderLayout(4, 4));
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));

        controls.add(new JLabel("Alert Filter:"));
        controls.add(alertTypeBox);
        controls.add(new JLabel("Near-Expiry Window (days):"));
        controls.add(warningDaysBox);

        JButton refreshButton = new JButton("Refresh Alerts");
        JButton exportButton = new JButton("Export Alerts to File");

        refreshButton.addActionListener(e -> loadAlerts());
        alertTypeBox.addActionListener(e -> loadAlerts());
        warningDaysBox.addActionListener(e -> loadAlerts());
        exportButton.addActionListener(e -> handleExport());

        controls.add(refreshButton);
        controls.add(exportButton);

        topPanel.add(controls, BorderLayout.NORTH);
        topPanel.add(summaryLabel, BorderLayout.SOUTH);

        alertTable.setRowHeight(25);
        alertTable.getColumnModel().getColumn(0).setPreferredWidth(90);
        alertTable.getColumnModel().getColumn(1).setPreferredWidth(130);
        alertTable.getColumnModel().getColumn(2).setPreferredWidth(230);
        alertTable.getColumnModel().getColumn(3).setPreferredWidth(410);
        alertTable.getColumnModel().getColumn(0).setCellRenderer(new SeverityRenderer());

        add(topPanel, BorderLayout.NORTH);
        add(new JScrollPane(alertTable), BorderLayout.CENTER);
    }

    public void loadAlerts() {
        try {
            Integer days = (Integer) warningDaysBox.getSelectedItem();
            int nearDays = days != null ? days : 30;
            String typeFilter = (String) alertTypeBox.getSelectedItem();

            ArrayList<StockAlert> allAlerts = inventoryManager.getStockAlerts(nearDays);
            visibleAlerts = new ArrayList<>();
            tableModel.setRowCount(0);

            int criticalCount = 0;
            int warningCount = 0;

            for (StockAlert alert : allAlerts) {
                if (!matchesTypeFilter(alert, typeFilter)) {
                    continue;
                }
                visibleAlerts.add(alert);

                if ("CRITICAL".equals(alert.getSeverity())) {
                    criticalCount++;
                } else {
                    warningCount++;
                }

                tableModel.addRow(new Object[] {
                        alert.getSeverity(),
                        alert.getAlertType(),
                        alert.getMedicineLabel(),
                        alert.getDetails()
                });
            }

            summaryLabel.setText(String.format(
                    "Active alerts: %d  |  Critical: %d  |  High / Warning: %d  (Expiry window: %d days)",
                    visibleAlerts.size(), criticalCount, warningCount, nearDays
            ));
        } catch (AccessDeniedException | SQLException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Notice", JOptionPane.WARNING_MESSAGE);
        }
    }

    private boolean matchesTypeFilter(StockAlert alert, String filter) {
        if (filter == null || "ALL".equals(filter)) {
            return true;
        }
        String type = alert.getAlertType();
        if ("LOW_STOCK".equals(filter)) {
            return "LOW STOCK".equals(type) || "OUT OF STOCK".equals(type);
        }
        if ("EXPIRING_SOON".equals(filter)) {
            return "EXPIRING SOON".equals(type);
        }
        if ("EXPIRED".equals(filter)) {
            return "EXPIRED BATCH".equals(type);
        }
        return true;
    }

    private void handleExport() {
        try {
            File file = inventoryManager.exportAlertsToFile(visibleAlerts);
            JOptionPane.showMessageDialog(
                    this,
                    "Stock alerts report exported to:\n" + file.getPath(),
                    "Export Complete",
                    JOptionPane.INFORMATION_MESSAGE
            );
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(
                    this,
                    "Failed to export alerts: " + ex.getMessage(),
                    "Export Error",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private static class SeverityRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            Component comp = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            if (!isSelected && value != null) {
                String sev = value.toString();
                if ("CRITICAL".equals(sev)) {
                    comp.setBackground(new Color(255, 224, 224));
                    comp.setForeground(new Color(150, 20, 20));
                } else if ("HIGH".equals(sev)) {
                    comp.setBackground(new Color(255, 238, 210));
                    comp.setForeground(new Color(145, 75, 0));
                } else {
                    comp.setBackground(new Color(255, 250, 215));
                    comp.setForeground(new Color(120, 90, 0));
                }
            }
            return comp;
        }
    }
}
