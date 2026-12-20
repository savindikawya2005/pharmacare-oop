package pharmacy.ui;

import pharmacy.error.AccessDeniedException;
import pharmacy.error.InvalidInputException;
import pharmacy.error.ReportGenerationException;
import pharmacy.model.InventoryReport;
import pharmacy.model.MedicineCategory;
import pharmacy.model.ReportType;
import pharmacy.reports.ReportCheck;
import pharmacy.reports.ReportManager;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.io.File;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Map;

// Tab 3: Inventory valuation, stock health, and category breakdown report.
public class InventoryReportPanel extends JPanel {

    private final ReportManager reportManager;
    private final SalesReportPanel.PresetSaveHandler presetSaveHandler;

    private final JComboBox<String> categoryBox = new JComboBox<>();
    private final JComboBox<String> healthBox = new JComboBox<>(
            new String[] { "ALL", "HEALTHY", "LOW_STOCK", "OUT_OF_STOCK", "EXPIRING_SOON", "EXPIRED" });
    private final JTextField expiryDaysField = new JTextField("30", 4);
    private final JTextField searchField = new JTextField(14);
    private final JLabel kpiLabel = new JLabel(" ");

    private final DefaultTableModel stockModel = new DefaultTableModel(
            new String[] { "Code", "Medicine", "Strength", "Category", "Price (LKR)",
                    "Reorder", "Saleable Qty", "Expired Qty", "Stock Value (LKR)",
                    "Nearest Expiry", "Health Status" }, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable stockTable = new JTable(stockModel);

    private final DefaultTableModel categoryModel = new DefaultTableModel(
            new String[] { "Category", "Saleable Units", "Retail Stock Value (LKR)" }, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable categoryTable = new JTable(categoryModel);

    private InventoryReport currentReport;

    public InventoryReportPanel(ReportManager reportManager, SalesReportPanel.PresetSaveHandler presetSaveHandler) {
        this.reportManager = reportManager;
        this.presetSaveHandler = presetSaveHandler;

        categoryBox.addItem("ALL");
        for (MedicineCategory cat : MedicineCategory.values()) {
            categoryBox.addItem(cat.name());
        }

        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        buildLayout();
        loadReport();
    }

    private void buildLayout() {
        JPanel topPanel = new JPanel(new BorderLayout(4, 4));
        JPanel filterRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));

        filterRow.add(new JLabel("Category:"));
        filterRow.add(categoryBox);
        filterRow.add(new JLabel("Health:"));
        filterRow.add(healthBox);
        filterRow.add(new JLabel("Expiry Days:"));
        filterRow.add(expiryDaysField);
        filterRow.add(new JLabel("Search:"));
        filterRow.add(searchField);

        JButton generateBtn = new JButton("Generate");
        JButton resetBtn = new JButton("Reset");
        JButton exportTxtBtn = new JButton("Export TXT");
        JButton exportCsvBtn = new JButton("Export CSV");
        JButton savePresetBtn = new JButton("Save Preset");

        generateBtn.addActionListener(e -> loadReport());
        resetBtn.addActionListener(e -> resetFilters());
        exportTxtBtn.addActionListener(e -> handleExport(false));
        exportCsvBtn.addActionListener(e -> handleExport(true));
        savePresetBtn.addActionListener(e -> handleSavePreset());

        filterRow.add(generateBtn);
        filterRow.add(resetBtn);
        filterRow.add(exportTxtBtn);
        filterRow.add(exportCsvBtn);
        filterRow.add(savePresetBtn);

        kpiLabel.setFont(new Font("SansSerif", Font.BOLD, 12));
        kpiLabel.setForeground(new Color(30, 110, 85));
        topPanel.add(filterRow, BorderLayout.NORTH);
        topPanel.add(kpiLabel, BorderLayout.SOUTH);

        stockTable.setRowHeight(24);
        stockTable.getColumnModel().getColumn(10).setCellRenderer(new HealthRenderer());
        categoryTable.setRowHeight(22);

        JPanel bottomPanel = new JPanel(new BorderLayout());
        bottomPanel.setBorder(BorderFactory.createTitledBorder("Category Stock Valuation Summary"));
        bottomPanel.add(new JScrollPane(categoryTable), BorderLayout.CENTER);

        JSplitPane splitPane = new JSplitPane(JSplitPane.VERTICAL_SPLIT, new JScrollPane(stockTable), bottomPanel);
        splitPane.setResizeWeight(0.65);

        add(topPanel, BorderLayout.NORTH);
        add(splitPane, BorderLayout.CENTER);
    }

    public void applyPreset(String filterSummary) {
        categoryBox.setSelectedItem("ALL");
        healthBox.setSelectedItem("ALL");
        expiryDaysField.setText("30");
        searchField.setText("");

        if (filterSummary != null && !filterSummary.trim().isEmpty()) {
            for (String part : filterSummary.split(";")) {
                String[] kv = part.split("=", 2);
                if (kv.length != 2) {
                    continue;
                }
                String key = kv[0].trim().toUpperCase();
                String val = kv[1].trim().toUpperCase();
                if ("CATEGORY".equals(key)) {
                    categoryBox.setSelectedItem(val);
                } else if ("HEALTH".equals(key)) {
                    healthBox.setSelectedItem(val);
                } else if ("DAYS".equals(key)) {
                    expiryDaysField.setText(val);
                }
            }
        }
        loadReport();
    }

    private void resetFilters() {
        categoryBox.setSelectedIndex(0);
        healthBox.setSelectedIndex(0);
        expiryDaysField.setText("30");
        searchField.setText("");
        loadReport();
    }

    public void loadReport() {
        try {
            String category = (String) categoryBox.getSelectedItem();
            String health = (String) healthBox.getSelectedItem();
            int days = ReportCheck.checkExpiryWindowDays(expiryDaysField.getText());
            String keyword = searchField.getText();

            currentReport = reportManager.generateInventoryReport(category, health, days, keyword);

            stockModel.setRowCount(0);
            for (String[] row : currentReport.getTableRows()) {
                stockModel.addRow(row);
            }

            categoryModel.setRowCount(0);
            for (Map.Entry<String, Integer> entry : currentReport.getUnitsByCategory().entrySet()) {
                String cat = entry.getKey();
                double val = currentReport.getValueByCategory().getOrDefault(cat, 0.0);
                categoryModel.addRow(new Object[] { cat, entry.getValue(), String.format("%.2f", val) });
            }

            kpiLabel.setText(String.format(
                    "Medicines: %d (Active: %d)  |  Saleable Units: %d  |  Expired Units: %d  |  Retail Value: LKR %,.2f  |  Out/Low: %d/%d  |  Expiring (<=%dd): %d",
                    currentReport.getTotalMedicines(),
                    currentReport.getActiveMedicines(),
                    currentReport.getTotalSaleableUnits(),
                    currentReport.getTotalExpiredUnits(),
                    currentReport.getTotalRetailValue(),
                    currentReport.getOutOfStockCount(),
                    currentReport.getLowStockCount(),
                    currentReport.getExpiryWindowDays(),
                    currentReport.getExpiringSoonCount()
            ));
        } catch (InvalidInputException | AccessDeniedException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Notice", JOptionPane.WARNING_MESSAGE);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Database error generating inventory report: " + ex.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void handleExport(boolean csv) {
        try {
            File file = csv
                    ? reportManager.exportReportToCsv(currentReport)
                    : reportManager.exportReportToText(currentReport);
            JOptionPane.showMessageDialog(this,
                    "Inventory report exported to:\n" + file.getPath(),
                    "Export Complete",
                    JOptionPane.INFORMATION_MESSAGE);
        } catch (AccessDeniedException | ReportGenerationException | IOException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Export Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void handleSavePreset() {
        if (presetSaveHandler == null) {
            return;
        }
        try {
            int days = ReportCheck.checkExpiryWindowDays(expiryDaysField.getText());
            String summary = "CATEGORY=" + categoryBox.getSelectedItem()
                    + ";HEALTH=" + healthBox.getSelectedItem()
                    + ";DAYS=" + days;
            presetSaveHandler.onSavePreset(ReportType.INVENTORY, null, null, summary, "Custom Inventory Report");
        } catch (InvalidInputException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Validation", JOptionPane.WARNING_MESSAGE);
        }
    }

    private static class HealthRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            Component comp = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            if (!isSelected && value != null) {
                String st = value.toString();
                if ("OUT OF STOCK".equals(st)) {
                    comp.setBackground(new Color(255, 224, 224));
                    comp.setForeground(new Color(150, 20, 20));
                } else if ("LOW STOCK".equals(st) || "EXPIRING SOON".equals(st) || "HAS EXPIRED".equals(st)) {
                    comp.setBackground(new Color(255, 243, 210));
                    comp.setForeground(new Color(145, 75, 0));
                } else if ("HEALTHY".equals(st)) {
                    comp.setBackground(new Color(224, 247, 232));
                    comp.setForeground(new Color(20, 110, 50));
                } else {
                    comp.setBackground(new Color(235, 238, 242));
                    comp.setForeground(Color.DARK_GRAY);
                }
            }
            return comp;
        }
    }
}
