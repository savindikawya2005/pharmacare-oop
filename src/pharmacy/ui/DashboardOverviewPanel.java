package pharmacy.ui;

import pharmacy.error.AccessDeniedException;
import pharmacy.error.InvalidInputException;
import pharmacy.model.DashboardStats;
import pharmacy.reports.ReportCheck;
import pharmacy.reports.ReportManager;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.sql.SQLException;
import java.time.LocalDate;

// Tab 1: Executive Dashboard showing pharmacy-wide KPIs, charts, and urgent operational alerts.
public class DashboardOverviewPanel extends JPanel {

    private final ReportManager reportManager;

    private final JTextField fromField = new JTextField(LocalDate.now().minusDays(30).toString(), 9);
    private final JTextField toField = new JTextField(LocalDate.now().toString(), 9);
    private final JLabel statusInfoLabel = new JLabel(" ");

    // KPI card labels
    private final JLabel salesValueLabel = new JLabel("LKR 0.00");
    private final JLabel salesSubLabel = new JLabel(" ");
    private final JLabel stockValueLabel = new JLabel("LKR 0.00");
    private final JLabel stockSubLabel = new JLabel(" ");
    private final JLabel alertValueLabel = new JLabel("0");
    private final JLabel alertSubLabel = new JLabel(" ");
    private final JLabel purchaseValueLabel = new JLabel("LKR 0.00");
    private final JLabel purchaseSubLabel = new JLabel(" ");

    private final ReportChartPanel revenueChart = new ReportChartPanel(
            "Daily Sales Revenue (LKR)", ReportChartPanel.Orientation.VERTICAL, new Color(28, 118, 168));
    private final ReportChartPanel stockCategoryChart = new ReportChartPanel(
            "Inventory Retail Value by Category (LKR)", ReportChartPanel.Orientation.HORIZONTAL, new Color(46, 139, 108));

    private final DefaultTableModel attentionModel = new DefaultTableModel(
            new String[] { "Module", "Item / Reference", "Action Required", "Priority" }, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable attentionTable = new JTable(attentionModel);

    public DashboardOverviewPanel(ReportManager reportManager) {
        this.reportManager = reportManager;
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        buildLayout();
        loadDashboard();
    }

    private void buildLayout() {
        // Top filter & preset strip
        JPanel topBar = new JPanel(new BorderLayout(6, 4));
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));

        JButton last7Btn = new JButton("Last 7 Days");
        JButton last30Btn = new JButton("Last 30 Days");
        JButton thisMonthBtn = new JButton("This Month");
        JButton allTimeBtn = new JButton("All Time");
        JButton refreshBtn = new JButton("Refresh Dashboard");

        last7Btn.addActionListener(e -> applyDatePreset(LocalDate.now().minusDays(7), LocalDate.now()));
        last30Btn.addActionListener(e -> applyDatePreset(LocalDate.now().minusDays(30), LocalDate.now()));
        thisMonthBtn.addActionListener(e -> applyDatePreset(LocalDate.now().withDayOfMonth(1), LocalDate.now()));
        allTimeBtn.addActionListener(e -> applyDatePreset(null, null));
        refreshBtn.addActionListener(e -> loadDashboard());

        controls.add(new JLabel("From:"));
        controls.add(fromField);
        controls.add(new JLabel("To:"));
        controls.add(toField);
        controls.add(refreshBtn);
        controls.add(last7Btn);
        controls.add(last30Btn);
        controls.add(thisMonthBtn);
        controls.add(allTimeBtn);

        statusInfoLabel.setForeground(new Color(70, 80, 95));
        topBar.add(controls, BorderLayout.NORTH);
        topBar.add(statusInfoLabel, BorderLayout.SOUTH);

        // KPI Cards row
        JPanel kpiRow = new JPanel(new GridLayout(1, 4, 10, 10));
        kpiRow.add(createKpiCard("Sales & Billing", salesValueLabel, salesSubLabel, new Color(22, 95, 145)));
        kpiRow.add(createKpiCard("Inventory Valuation", stockValueLabel, stockSubLabel, new Color(36, 125, 95)));
        kpiRow.add(createKpiCard("Stock & Expiry Alerts", alertValueLabel, alertSubLabel, new Color(185, 85, 25)));
        kpiRow.add(createKpiCard("Purchasing & Operations", purchaseValueLabel, purchaseSubLabel, new Color(95, 75, 155)));

        // Charts row
        JPanel chartsRow = new JPanel(new GridLayout(1, 2, 10, 10));
        chartsRow.add(revenueChart);
        chartsRow.add(stockCategoryChart);

        JPanel upperSection = new JPanel(new BorderLayout(10, 10));
        upperSection.add(kpiRow, BorderLayout.NORTH);
        upperSection.add(chartsRow, BorderLayout.CENTER);

        // Bottom attention table
        JPanel bottomSection = new JPanel(new BorderLayout(4, 4));
        bottomSection.setBorder(BorderFactory.createTitledBorder("Items Requiring Attention"));

        attentionTable.setRowHeight(24);
        attentionTable.getColumnModel().getColumn(0).setPreferredWidth(95);
        attentionTable.getColumnModel().getColumn(1).setPreferredWidth(210);
        attentionTable.getColumnModel().getColumn(2).setPreferredWidth(460);
        attentionTable.getColumnModel().getColumn(3).setPreferredWidth(95);
        attentionTable.getColumnModel().getColumn(3).setCellRenderer(new PriorityRenderer());

        JScrollPane tableScroll = new JScrollPane(attentionTable);
        tableScroll.setPreferredSize(new java.awt.Dimension(900, 165));
        bottomSection.add(tableScroll, BorderLayout.CENTER);

        JPanel centerWrap = new JPanel(new BorderLayout(10, 10));
        centerWrap.add(upperSection, BorderLayout.CENTER);
        centerWrap.add(bottomSection, BorderLayout.SOUTH);

        add(topBar, BorderLayout.NORTH);
        add(centerWrap, BorderLayout.CENTER);
    }

    private JPanel createKpiCard(String heading, JLabel valueLabel, JLabel subLabel, Color accent) {
        JPanel card = new JPanel(new GridLayout(3, 1, 2, 2));
        card.setBackground(Color.WHITE);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(3, 1, 1, 1, accent),
                BorderFactory.createEmptyBorder(8, 10, 8, 10)
        ));

        JLabel titleLbl = new JLabel(heading);
        titleLbl.setFont(new Font("SansSerif", Font.BOLD, 12));
        titleLbl.setForeground(new Color(85, 95, 108));

        valueLabel.setFont(new Font("SansSerif", Font.BOLD, 17));
        valueLabel.setForeground(accent);

        subLabel.setFont(new Font("SansSerif", Font.PLAIN, 11));
        subLabel.setForeground(new Color(65, 75, 85));

        card.add(titleLbl);
        card.add(valueLabel);
        card.add(subLabel);
        return card;
    }

    private void applyDatePreset(LocalDate from, LocalDate to) {
        fromField.setText(from != null ? from.toString() : "");
        toField.setText(to != null ? to.toString() : "");
        loadDashboard();
    }

    public void loadDashboard() {
        try {
            LocalDate from = ReportCheck.checkOptionalDate(fromField.getText(), "From Date");
            LocalDate to = ReportCheck.checkOptionalDate(toField.getText(), "To Date");

            DashboardStats stats = reportManager.loadDashboardStats(from, to);

            salesValueLabel.setText(String.format("LKR %,.2f", stats.getPeriodSalesRevenue()));
            salesSubLabel.setText(String.format("%d invoices  |  Due: LKR %,.2f",
                    stats.getPeriodInvoiceCount(), stats.getOutstandingReceivables()));

            stockValueLabel.setText(String.format("LKR %,.2f", stats.getStockRetailValue()));
            stockSubLabel.setText(String.format("%d active SKUs  |  %d saleable units",
                    stats.getActiveMedicinesCount(), stats.getTotalSaleableUnits()));

            int totalWarnings = stats.getOutOfStockCount() + stats.getLowStockCount()
                    + stats.getNearExpiryBatchCount() + stats.getExpiredBatchCount();
            alertValueLabel.setText(totalWarnings + " Warnings");
            alertSubLabel.setText(String.format("Low/Out: %d  |  Expiring/Exp: %d  |  Rx Pending: %d",
                    stats.getLowStockCount() + stats.getOutOfStockCount(),
                    stats.getNearExpiryBatchCount() + stats.getExpiredBatchCount(),
                    stats.getPendingPrescriptionsCount()));

            purchaseValueLabel.setText(String.format("LKR %,.2f", stats.getPeriodPurchaseSpend()));
            purchaseSubLabel.setText(String.format("Open POs: %d (Overdue: %d)  |  Suppliers: %d",
                    stats.getOpenPurchaseOrders(), stats.getOverduePurchaseOrders(), stats.getActiveSuppliersCount()));

            revenueChart.setData(stats.getRevenueByDay());
            stockCategoryChart.setData(stats.getStockValueByCategory());

            attentionModel.setRowCount(0);
            for (String[] row : stats.getAttentionItems()) {
                attentionModel.addRow(row);
            }

            String periodLabel = (from == null && to == null)
                    ? "All Time"
                    : (from != null ? from : "Start") + " to " + (to != null ? to : "Today");
            statusInfoLabel.setText(String.format(
                    "Period: %s  |  Active Customers: %d  |  Active Staff: %d  |  Collected: LKR %,.2f",
                    periodLabel, stats.getActiveCustomersCount(), stats.getActiveUsersCount(),
                    stats.getPeriodCollectedAmount()
            ));
        } catch (InvalidInputException | AccessDeniedException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Validation / Access", JOptionPane.WARNING_MESSAGE);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Database error loading dashboard: " + ex.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private static class PriorityRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            Component comp = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            if (!isSelected && value != null) {
                String p = value.toString();
                if ("CRITICAL".equals(p)) {
                    comp.setBackground(new Color(255, 224, 224));
                    comp.setForeground(new Color(150, 20, 20));
                } else if ("HIGH".equals(p)) {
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
