package pharmacy.ui;

import pharmacy.error.AccessDeniedException;
import pharmacy.error.InvalidInputException;
import pharmacy.error.ReportGenerationException;
import pharmacy.model.ReportType;
import pharmacy.model.SalesReport;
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
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.io.File;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Map;

// Tab 2: Sales & Billing report with filters, top selling medicines, payment breakdown, and exports.
public class SalesReportPanel extends JPanel {

    public interface PresetSaveHandler {
        void onSavePreset(ReportType type, LocalDate from, LocalDate to, String filterSummary, String suggestedTitle);
    }

    private final ReportManager reportManager;
    private final PresetSaveHandler presetSaveHandler;

    private final JTextField fromField = new JTextField(LocalDate.now().minusDays(30).toString(), 9);
    private final JTextField toField = new JTextField(LocalDate.now().toString(), 9);
    private final JComboBox<String> statusBox = new JComboBox<>(
            new String[] { "ALL", "PAID", "PARTIAL", "PENDING", "VOIDED" });
    private final JComboBox<String> paymentBox = new JComboBox<>(
            new String[] { "ALL", "CASH", "CARD", "BANK_TRANSFER" });
    private final JTextField searchField = new JTextField(12);
    private final JLabel kpiLabel = new JLabel(" ");

    private final DefaultTableModel invoiceModel = new DefaultTableModel(
            new String[] { "Invoice No", "Date", "Customer", "Cashier", "Rx Ref",
                    "Subtotal", "Discount", "Net Total", "Paid", "Balance", "Method", "Status" }, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable invoiceTable = new JTable(invoiceModel);

    private final DefaultTableModel topMedModel = new DefaultTableModel(
            new String[] { "Code", "Medicine", "Qty Sold", "Revenue (LKR)" }, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable topMedTable = new JTable(topMedModel);

    private final DefaultTableModel breakdownModel = new DefaultTableModel(
            new String[] { "Breakdown", "Name", "Amount (LKR)" }, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable breakdownTable = new JTable(breakdownModel);

    private SalesReport currentReport;

    public SalesReportPanel(ReportManager reportManager, PresetSaveHandler presetSaveHandler) {
        this.reportManager = reportManager;
        this.presetSaveHandler = presetSaveHandler;

        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        buildLayout();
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
        filterRow.add(new JLabel("Payment:"));
        filterRow.add(paymentBox);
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
        kpiLabel.setForeground(new Color(22, 90, 130));
        topPanel.add(filterRow, BorderLayout.NORTH);
        topPanel.add(kpiLabel, BorderLayout.SOUTH);

        invoiceTable.setRowHeight(24);
        JScrollPane mainScroll = new JScrollPane(invoiceTable);

        topMedTable.setRowHeight(22);
        breakdownTable.setRowHeight(22);

        JPanel leftBottom = new JPanel(new BorderLayout());
        leftBottom.setBorder(BorderFactory.createTitledBorder("Top Selling Medicines"));
        leftBottom.add(new JScrollPane(topMedTable), BorderLayout.CENTER);

        JPanel rightBottom = new JPanel(new BorderLayout());
        rightBottom.setBorder(BorderFactory.createTitledBorder("Payment Methods & Cashier Totals"));
        rightBottom.add(new JScrollPane(breakdownTable), BorderLayout.CENTER);

        JSplitPane bottomSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftBottom, rightBottom);
        bottomSplit.setResizeWeight(0.55);

        JSplitPane mainSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT, mainScroll, bottomSplit);
        mainSplit.setResizeWeight(0.60);

        add(topPanel, BorderLayout.NORTH);
        add(mainSplit, BorderLayout.CENTER);
    }

    public void applyPreset(LocalDate from, LocalDate to, String filterSummary) {
        fromField.setText(from != null ? from.toString() : "");
        toField.setText(to != null ? to.toString() : "");
        statusBox.setSelectedItem("ALL");
        paymentBox.setSelectedItem("ALL");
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
                } else if ("PAYMENT".equals(key)) {
                    paymentBox.setSelectedItem(val);
                }
            }
        }
        loadReport();
    }

    private void resetFilters() {
        fromField.setText(LocalDate.now().minusDays(30).toString());
        toField.setText(LocalDate.now().toString());
        statusBox.setSelectedIndex(0);
        paymentBox.setSelectedIndex(0);
        searchField.setText("");
        loadReport();
    }

    public void loadReport() {
        try {
            LocalDate from = ReportCheck.checkOptionalDate(fromField.getText(), "From Date");
            LocalDate to = ReportCheck.checkOptionalDate(toField.getText(), "To Date");
            String status = (String) statusBox.getSelectedItem();
            String payment = (String) paymentBox.getSelectedItem();
            String keyword = searchField.getText();

            currentReport = reportManager.generateSalesReport(from, to, status, payment, keyword);

            invoiceModel.setRowCount(0);
            for (String[] row : currentReport.getTableRows()) {
                invoiceModel.addRow(row);
            }

            topMedModel.setRowCount(0);
            for (String[] med : currentReport.getTopMedicines()) {
                topMedModel.addRow(med);
            }

            breakdownModel.setRowCount(0);
            for (Map.Entry<String, Double> entry : currentReport.getRevenueByPaymentMethod().entrySet()) {
                breakdownModel.addRow(new Object[] { "Payment Method", entry.getKey(), String.format("%.2f", entry.getValue()) });
            }
            for (Map.Entry<String, Double> entry : currentReport.getRevenueByCashier().entrySet()) {
                breakdownModel.addRow(new Object[] { "Cashier Sales", entry.getKey(), String.format("%.2f", entry.getValue()) });
            }

            kpiLabel.setText(String.format(
                    "Invoices: %d (Paid: %d | Partial: %d | Voided: %d)  |  Gross: LKR %,.2f  |  Discounts: LKR %,.2f  |  Net Revenue: LKR %,.2f  |  Collected: LKR %,.2f  |  Due: LKR %,.2f",
                    currentReport.getTotalInvoices(),
                    currentReport.getPaidInvoices(),
                    currentReport.getPartialInvoices(),
                    currentReport.getVoidedInvoices(),
                    currentReport.getGrossSales(),
                    currentReport.getTotalDiscounts(),
                    currentReport.getNetRevenue(),
                    currentReport.getTotalCollected(),
                    currentReport.getOutstandingBalance()
            ));
        } catch (InvalidInputException | AccessDeniedException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Notice", JOptionPane.WARNING_MESSAGE);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Database error generating sales report: " + ex.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void handleExport(boolean csv) {
        try {
            File file = csv
                    ? reportManager.exportReportToCsv(currentReport)
                    : reportManager.exportReportToText(currentReport);
            JOptionPane.showMessageDialog(this,
                    "Sales report exported to:\n" + file.getPath(),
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

            String summary = "STATUS=" + statusBox.getSelectedItem() + ";PAYMENT=" + paymentBox.getSelectedItem();
            presetSaveHandler.onSavePreset(ReportType.SALES, from, to, summary, "Custom Sales Report");
        } catch (InvalidInputException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Validation", JOptionPane.WARNING_MESSAGE);
        }
    }
}
