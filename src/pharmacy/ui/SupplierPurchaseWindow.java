package pharmacy.ui;

import pharmacy.inventory.InventoryManager;
import pharmacy.supplier.PurchaseManager;
import pharmacy.supplier.SupplierManager;

import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JTabbedPane;

// Main window for Member 5: Suppliers, Purchase Orders, and Stock Receipt (GRN).
public class SupplierPurchaseWindow extends JDialog {

    private final SupplierManager supplierManager = new SupplierManager();
    private final InventoryManager inventoryManager = new InventoryManager();
    private final PurchaseManager purchaseManager = new PurchaseManager(inventoryManager, supplierManager);

    private final JTabbedPane tabbedPane = new JTabbedPane();
    private SupplierPanel supplierPanel;
    private PurchaseOrderPanel purchaseOrderPanel;
    private StockReceiptPanel stockReceiptPanel;

    public SupplierPurchaseWindow(JFrame parent) {
        super(parent, "Supplier & Purchase Management", true);
        setSize(1060, 660);
        setLocationRelativeTo(parent);

        buildLayout();
    }

    private void buildLayout() {
        supplierPanel = new SupplierPanel(supplierManager, () -> {
            if (purchaseOrderPanel != null) {
                purchaseOrderPanel.reloadSupplierFilter();
            }
        });

        purchaseOrderPanel = new PurchaseOrderPanel(
                supplierManager,
                purchaseManager,
                inventoryManager,
                this::openReceiveTabForOrder
        );

        stockReceiptPanel = new StockReceiptPanel(purchaseManager, () -> {
            if (purchaseOrderPanel != null) {
                purchaseOrderPanel.loadOrders();
            }
        });

        tabbedPane.addTab("Suppliers", supplierPanel);
        tabbedPane.addTab("Purchase Orders", purchaseOrderPanel);
        tabbedPane.addTab("Stock Receipt (GRN)", stockReceiptPanel);

        tabbedPane.addChangeListener(e -> {
            int index = tabbedPane.getSelectedIndex();
            if (index == 0) {
                supplierPanel.loadSuppliers();
            } else if (index == 1) {
                purchaseOrderPanel.reloadSupplierFilter();
                purchaseOrderPanel.loadOrders();
            } else if (index == 2) {
                stockReceiptPanel.reloadData(null);
            }
        });

        add(tabbedPane);
    }

    private void openReceiveTabForOrder(int poId) {
        tabbedPane.setSelectedIndex(2);
        stockReceiptPanel.reloadData(poId);
    }
}
