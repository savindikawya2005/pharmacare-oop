package pharmacy.ui;

import pharmacy.error.AccessDeniedException;
import pharmacy.error.InvalidInputException;
import pharmacy.error.ReportGenerationException;
import pharmacy.model.PurchaseReport;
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
import java.time.LocalDate;
import java.util.Map;

// Tab 4: Supplier & Purchase Orders report with spend analysis and overdue tracking.
public class PurchaseReportPanel extends JPanel {

    private final ReportManager reportManager;
    private final SalesReportPanel.PresetSaveHandler presetSaveHandler;

    private final JTextField fromField = new JTextField(LocalDate.now().minusDays(30).toString(), 9);
    private final JTextField toField = new JTextField(LocalDate.now().toString(), 9);
    private final JComboBox<String> statusBox = new JComboBox<>(
            new String[] { "ALL", "PENDING", "ORDERED", "PARTIAL", "RECEIVED", "CANCELLED" });
    private final JComboBox<ReportManager.SupplierOption> supplierBox = new JComboBox<>();
    private final JTextField searchField = new JTextField(12);
    private final JLabel kpiLabel = new JLabel(" ");

    private final DefaultTableModel poModel = new DefaultTableModel(
            new String[] { "PO Number", "Order Date", "Expected Date", "Supplier", "Type",
                    "Status", "Ordered Qty", "Received Qty", "Order Value (LKR)", "Delivery Alert" }, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable poTable = new JTable(poModel);

    private final DefaultTableModel supplierSpendModel = new DefaultTableModel(
            new String[] { "Supplier", "Total Ordered Spend (LKR)" }, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable supplierSpendTable = new JTable(supplierSpendModel);

    private PurchaseReport currentReport;

    public PurchaseReportPanel(ReportManager reportManager, SalesReportPanel.PresetSaveHandler presetSaveHandler) {
        this.reportManager = reportManager;
        this.presetSaveHandler = presetSaveHandler;

        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        buildLayout();
        reloadSuppliers();
        loadReport();
    }

    private void buildLayout() {
        JPanel topPanel = new JPanel(new BorderLayout(4, 4));
        JPanel filterRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));

        filterRow.add(new JLabel("From:"));
        filterRow.add(fromField);
        filterRow.add(new JLabel("To:"));
        filterRow.add(toField);
        filterRow.add(new JLabel("Status:"));
        filterRow.add(statusBox);
        filterRow.add(new JLabel("Supplier:"));
        filterRow.add(supplierBox);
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
        kpiLabel.setForeground(new Color(85, 65, 145));
        topPanel.add(filterRow, BorderLayout.NORTH);
        topPanel.add(kpiLabel, BorderLayout.SOUTH);

        poTable.setRowHeight(24);
        poTable.getColumnModel().getColumn(9).setCellRenderer(new OverdueRenderer());
        supplierSpendTable.setRowHeight(22);

        JPanel bottomPanel = new JPanel(new BorderLayout());
        bottomPanel.setBorder(BorderFactory.createTitledBorder("Supplier Spend Summary (Excluding Cancelled Orders)"));
        bottomPanel.add(new JScrollPane(supplierSpendTable), BorderLayout.CENTER);

        JSplitPane splitPane = new JSplitPane(JSplitPane.VERTICAL_SPLIT, new JScrollPane(poTable), bottomPanel);
        splitPane.setResizeWeight(0.65);

        add(topPanel, BorderLayout.NORTH);
        add(splitPane, BorderLayout.CENTER);
    }

    public void reloadSuppliers() {
        try {
            ReportManager.SupplierOption current = (ReportManager.SupplierOption) supplierBox.getSelectedItem();
            int selectedId = current != null ? current.getSupplierId() : 0;

            supplierBox.removeAllItems();
            for (ReportManager.SupplierOption opt : reportManager.getSupplierFilterOptions()) {
                supplierBox.addItem(opt);
                if (opt.getSupplierId() == selectedId) {
                    supplierBox.setSelectedItem(opt);
                }
            }
        } catch (AccessDeniedException | SQLException ex) {
            supplierBox.removeAllItems();
            supplierBox.addItem(new ReportManager.SupplierOption(0, "ALL SUPPLIERS"));
        }
    }

    public void applyPreset(LocalDate from, LocalDate to, String filterSummary) {
        reloadSuppliers();
        fromField.setText(from != null ? from.toString() : "");
        toField.setText(to != null ? to.toString() : "");
        statusBox.setSelectedItem("ALL");
        if (supplierBox.getItemCount() > 0) {
            supplierBox.setSelectedIndex(0);
        }
        searchField.setText("");

        if (filterSummary != null && !filterSummary.trim().isEmpty()) {
            for (String part : filterSummary.split(";")) {
                String[] kv = part.split("=", 2);
                if (kv.length != 2) {
                    continue;
                }
                String key = kv[0].trim().toUpperCase();
                String val = kv[1].trim().toUpperCase();
                if ("STATUS".equals(key)) {
                    statusBox.setSelectedItem(val);
                } else if ("SUPPLIER".equals(key)) {
                    try {
                        int targetId = Integer.parseInt(val);
                        for (int i = 0; i < supplierBox.getItemCount(); i++) {
                            if (supplierBox.getItemAt(i).getSupplierId() == targetId) {
                                supplierBox.setSelectedIndex(i);
                                break;
                            }
                        }
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        }
        loadReport();
    }

    private void resetFilters() {
        fromField.setText(LocalDate.now().minusDays(30).toString());
        toField.setText(LocalDate.now().toString());
        statusBox.setSelectedIndex(0);
        if (supplierBox.getItemCount() > 0) {
            supplierBox.setSelectedIndex(0);
        }
        searchField.setText("");
        loadReport();
    }

    public void loadReport() {
        try {
            LocalDate from = ReportCheck.checkOptionalDate(fromField.getText(), "From Date");
            LocalDate to = ReportCheck.checkOptionalDate(toField.getText(), "To Date");
            String status = (String) statusBox.getSelectedItem();
            ReportManager.SupplierOption opt = (ReportManager.SupplierOption) supplierBox.getSelectedItem();
            int supplierId = opt != null ? opt.getSupplierId() : 0;
            String keyword = searchField.getText();

            currentReport = reportManager.generatePurchaseReport(from, to, status, supplierId, keyword);

            poModel.setRowCount(0);
            for (String[] row : currentReport.getTableRows()) {
                poModel.addRow(row);
            }

            supplierSpendModel.setRowCount(0);
            for (Map.Entry<String, Double> entry : currentReport.getSpendBySupplier().entrySet()) {
                supplierSpendModel.addRow(new Object[] { entry.getKey(), String.format("%.2f", entry.getValue()) });
            }

            kpiLabel.setText(String.format(
                    "POs: %d (Pending: %d | Ordered: %d | Partial: %d | Received: %d | Overdue: %d)  |  Ordered Value: LKR %,.2f  |  GRNs: %d (LKR %,.2f)",
                    currentReport.getTotalOrders(),
                    currentReport.getPendingOrders(),
                    currentReport.getOrderedCount(),
                    currentReport.getPartialOrders(),
                    currentReport.getReceivedOrders(),
                    currentReport.getOverdueOrders(),
                    currentReport.getTotalOrderedValue(),
                    currentReport.getTotalReceipts(),
                    currentReport.getTotalReceivedValue()
            ));
        } catch (InvalidInputException | AccessDeniedException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Notice", JOptionPane.WARNING_MESSAGE);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Database error generating purchase report: " + ex.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void handleExport(boolean csv) {
        try {
            File file = csv
                    ? reportManager.exportReportToCsv(currentReport)
                    : reportManager.exportReportToText(currentReport);
            JOptionPane.showMessageDialog(this,
                    "Purchase report exported to:\n" + file.getPath(),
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
            LocalDate from = ReportCheck.checkOptionalDate(fromField.getText(), "From Date");
            LocalDate to = ReportCheck.checkOptionalDate(toField.getText(), "To Date");
            ReportCheck.checkDateRange(from, to);

            ReportManager.SupplierOption opt = (ReportManager.SupplierOption) supplierBox.getSelectedItem();
            int supplierId = opt != null ? opt.getSupplierId() : 0;
            String summary = "STATUS=" + statusBox.getSelectedItem() + ";SUPPLIER=" + supplierId;
            presetSaveHandler.onSavePreset(ReportType.PURCHASE, from, to, summary, "Custom Purchase Report");
        } catch (InvalidInputException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Validation", JOptionPane.WARNING_MESSAGE);
        }
    }

    private static class OverdueRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            Component comp = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            if (!isSelected && value != null) {
                if ("OVERDUE".equals(value.toString())) {
                    comp.setBackground(new Color(255, 224, 224));
                    comp.setForeground(new Color(150, 20, 20));
                } else {
                    comp.setBackground(new Color(228, 246, 234));
                    comp.setForeground(new Color(25, 110, 50));
                }
            }
            return comp;
        }
    }
}
