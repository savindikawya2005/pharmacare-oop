package pharmacy.ui;

import pharmacy.model.ReportType;
import pharmacy.model.SavedReport;
import pharmacy.reports.ReportManager;

import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JTabbedPane;
import java.time.LocalDate;

// Main window for Member 6: Executive Dashboard, Sales/Inventory/Purchase Reports, and Saved Presets.
public class ReportsWindow extends JDialog {

    private final ReportManager reportManager = new ReportManager();
    private final JTabbedPane tabbedPane = new JTabbedPane();

    private DashboardOverviewPanel dashboardPanel;
    private SalesReportPanel salesPanel;
    private InventoryReportPanel inventoryPanel;
    private PurchaseReportPanel purchasePanel;
    private SavedReportsPanel savedReportsPanel;

    public ReportsWindow(JFrame parent) {
        super(parent, "Reports & Executive Dashboard", true);
        setSize(1120, 700);
        setLocationRelativeTo(parent);

        buildLayout();
    }

    private void buildLayout() {
        SalesReportPanel.PresetSaveHandler saveHandler = this::openSavedPresetsWithDraft;

        dashboardPanel = new DashboardOverviewPanel(reportManager);
        salesPanel = new SalesReportPanel(reportManager, saveHandler);
        inventoryPanel = new InventoryReportPanel(reportManager, saveHandler);
        purchasePanel = new PurchaseReportPanel(reportManager, saveHandler);
        savedReportsPanel = new SavedReportsPanel(reportManager, this::runSavedPreset);

        tabbedPane.addTab("Executive Dashboard", dashboardPanel);
        tabbedPane.addTab("Sales & Billing Report", salesPanel);
        tabbedPane.addTab("Inventory & Stock Report", inventoryPanel);
        tabbedPane.addTab("Purchase & Supplier Report", purchasePanel);
        tabbedPane.addTab("Saved Report Presets", savedReportsPanel);

        tabbedPane.addChangeListener(e -> {
            int index = tabbedPane.getSelectedIndex();
            if (index == 0) {
                dashboardPanel.loadDashboard();
            } else if (index == 4) {
                savedReportsPanel.loadPresets();
            }
        });

        add(tabbedPane);
    }

    private void openSavedPresetsWithDraft(ReportType type, LocalDate from, LocalDate to,
                                           String filterSummary, String suggestedTitle) {
        savedReportsPanel.prefillFromReportTab(type, from, to, filterSummary, suggestedTitle);
        tabbedPane.setSelectedIndex(4);
    }

    private void runSavedPreset(SavedReport preset) {
        if (preset.getReportType() == ReportType.SALES) {
            tabbedPane.setSelectedIndex(1);
            salesPanel.applyPreset(preset.getDateFrom(), preset.getDateTo(), preset.getFilterSummary());
        } else if (preset.getReportType() == ReportType.INVENTORY) {
            tabbedPane.setSelectedIndex(2);
            inventoryPanel.applyPreset(preset.getFilterSummary());
        } else if (preset.getReportType() == ReportType.PURCHASE) {
            tabbedPane.setSelectedIndex(3);
            purchasePanel.applyPreset(preset.getDateFrom(), preset.getDateTo(), preset.getFilterSummary());
        }
    }
}
