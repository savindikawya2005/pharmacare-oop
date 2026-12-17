package pharmacy.ui;

import pharmacy.error.AccessDeniedException;
import pharmacy.error.DuplicatePurchaseOrderException;
import pharmacy.error.InvalidInputException;
import pharmacy.error.InvalidPurchaseStateException;
import pharmacy.inventory.InventoryManager;
import pharmacy.model.Medicine;
import pharmacy.model.PurchaseOrder;
import pharmacy.model.PurchaseOrderItem;
import pharmacy.model.Supplier;
import pharmacy.supplier.PurchaseCheck;
import pharmacy.supplier.PurchaseManager;
import pharmacy.supplier.SupplierManager;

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
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Window;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.function.Consumer;

// Tab 2: Create, search, approve, cancel, delete, and export supplier purchase orders.
public class PurchaseOrderPanel extends JPanel {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final SupplierManager supplierManager;
    private final PurchaseManager purchaseManager;
    private final InventoryManager inventoryManager;
    private final Consumer<Integer> onReceiveStockRequested;

    // Top search & filter bar
    private final JTextField searchField = new JTextField(14);
    private final JComboBox<String> statusFilterBox = new JComboBox<>(
            new String[] { "ALL", "PENDING", "ORDERED", "PARTIAL", "RECEIVED", "CANCELLED", "OVERDUE" });
    private final JComboBox<SupplierChoice> supplierFilterBox = new JComboBox<>();
    private final JLabel summaryLabel = new JLabel(" ");

    // Left table: Purchase Orders list
    private final DefaultTableModel poTableModel = new DefaultTableModel(
            new String[] { "ID", "PO Number", "Supplier", "Order Date", "Expected", "Total (LKR)", "Status" }, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable poTable = new JTable(poTableModel);

    // Right side: Order details & items
    private final JLabel statusBanner = new JLabel("Select a purchase order to inspect.");
    private final JTextArea detailsArea = new JTextArea(6, 32);
    private final DefaultTableModel itemsTableModel = new DefaultTableModel(
            new String[] { "Code", "Medicine", "Ordered", "Received", "Remaining", "Unit Cost", "Line Total" }, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable itemsTable = new JTable(itemsTableModel);

    private final JButton approveBtn = new JButton("Approve / Mark Ordered");
    private final JButton receiveBtn = new JButton("Receive Stock ->");
    private final JButton cancelBtn = new JButton("Cancel Order");
    private final JButton deleteBtn = new JButton("Delete Order");
    private final JButton exportBtn = new JButton("Export PO Slip");

    private ArrayList<PurchaseOrder> currentList = new ArrayList<>();
    private PurchaseOrder selectedOrder = null;

    public PurchaseOrderPanel(SupplierManager supplierManager, PurchaseManager purchaseManager,
                              InventoryManager inventoryManager, Consumer<Integer> onReceiveStockRequested) {
        this.supplierManager = supplierManager;
        this.purchaseManager = purchaseManager;
        this.inventoryManager = inventoryManager;
        this.onReceiveStockRequested = onReceiveStockRequested;

        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        buildLayout();
        reloadSupplierFilter();
        loadOrders();
    }

    private void buildLayout() {
        // Top filter bar
        JPanel topPanel = new JPanel(new BorderLayout(6, 6));
        JPanel filterBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        filterBar.add(new JLabel("Search:"));
        filterBar.add(searchField);
        filterBar.add(new JLabel("Status:"));
        filterBar.add(statusFilterBox);
        filterBar.add(new JLabel("Supplier:"));
        filterBar.add(supplierFilterBox);

        JButton filterBtn = new JButton("Filter");
        JButton resetBtn = new JButton("Reset");
        JButton lowStockBtn = new JButton("Low-Stock Medicines");
        JButton newPoBtn = new JButton("+ New Purchase Order");

        filterBtn.addActionListener(e -> loadOrders());
        resetBtn.addActionListener(e -> {
            searchField.setText("");
            statusFilterBox.setSelectedIndex(0);
            if (supplierFilterBox.getItemCount() > 0) {
                supplierFilterBox.setSelectedIndex(0);
            }
            loadOrders();
        });
        lowStockBtn.addActionListener(e -> showLowStockDialog());
        newPoBtn.addActionListener(e -> openCreateOrderDialog());

        filterBar.add(filterBtn);
        filterBar.add(resetBtn);
        filterBar.add(lowStockBtn);
        filterBar.add(newPoBtn);

        topPanel.add(filterBar, BorderLayout.NORTH);
        topPanel.add(summaryLabel, BorderLayout.SOUTH);

        // Left PO table
        poTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        poTable.setRowHeight(24);
        poTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                showSelectedOrderDetails();
            }
        });
        JScrollPane leftScroll = new JScrollPane(poTable);
        leftScroll.setBorder(BorderFactory.createTitledBorder("Purchase Orders"));

        // Right PO details panel
        JPanel rightPanel = new JPanel(new BorderLayout(8, 8));
        rightPanel.setBorder(BorderFactory.createTitledBorder("Purchase Order Details & Line Items"));

        statusBanner.setFont(new Font("SansSerif", Font.BOLD, 12));
        statusBanner.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));

        detailsArea.setEditable(false);
        detailsArea.setLineWrap(true);
        detailsArea.setWrapStyleWord(true);
        detailsArea.setBackground(new Color(248, 250, 252));

        JPanel rightTop = new JPanel(new BorderLayout(4, 4));
        rightTop.add(statusBanner, BorderLayout.NORTH);
        rightTop.add(new JScrollPane(detailsArea), BorderLayout.CENTER);

        itemsTable.setRowHeight(22);
        JScrollPane itemsScroll = new JScrollPane(itemsTable);
        itemsScroll.setBorder(BorderFactory.createTitledBorder("Ordered Medicines"));

        JPanel actionPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        approveBtn.addActionListener(e -> handleApproveOrder());
        receiveBtn.addActionListener(e -> handleGoToReceive());
        cancelBtn.addActionListener(e -> handleCancelOrder());
        deleteBtn.addActionListener(e -> handleDeleteOrder());
        exportBtn.addActionListener(e -> handleExportOrder());

        actionPanel.add(approveBtn);
        actionPanel.add(receiveBtn);
        actionPanel.add(cancelBtn);
        actionPanel.add(deleteBtn);
        actionPanel.add(exportBtn);

        rightPanel.add(rightTop, BorderLayout.NORTH);
        rightPanel.add(itemsScroll, BorderLayout.CENTER);
        rightPanel.add(actionPanel, BorderLayout.SOUTH);

        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftScroll, rightPanel);
        splitPane.setDividerLocation(490);
        splitPane.setResizeWeight(0.5);

        add(topPanel, BorderLayout.NORTH);
        add(splitPane, BorderLayout.CENTER);

        updateActionButtons(null);
    }

    public void reloadSupplierFilter() {
        Object previous = supplierFilterBox.getSelectedItem();
        int prevId = (previous instanceof SupplierChoice) ? ((SupplierChoice) previous).supplierId : 0;

        supplierFilterBox.removeAllItems();
        supplierFilterBox.addItem(new SupplierChoice(0, "ALL SUPPLIERS"));

        try {
            for (Supplier s : supplierManager.getAllSuppliers()) {
                supplierFilterBox.addItem(new SupplierChoice(s.getSupplierId(), s.getDisplayName()));
            }
        } catch (AccessDeniedException | SQLException ex) {
            showError(ex.getMessage());
        }

        for (int i = 0; i < supplierFilterBox.getItemCount(); i++) {
            if (supplierFilterBox.getItemAt(i).supplierId == prevId) {
                supplierFilterBox.setSelectedIndex(i);
                break;
            }
        }
    }

    public void loadOrders() {
        try {
            String keyword = searchField.getText();
            String statusFilter = (String) statusFilterBox.getSelectedItem();
            SupplierChoice choice = (SupplierChoice) supplierFilterBox.getSelectedItem();
            int supplierId = choice != null ? choice.supplierId : 0;

            currentList = purchaseManager.findPurchaseOrders(keyword, statusFilter, supplierId);
            poTableModel.setRowCount(0);

            for (PurchaseOrder po : currentList) {
                String expectedText = po.getExpectedDate() != null ? po.getExpectedDate().toString() : "-";
                if (po.isOverdue()) {
                    expectedText += " (OVERDUE)";
                }
                poTableModel.addRow(new Object[] {
                        po.getDocumentId(),
                        po.getDocumentNo(),
                        po.getSupplierName(),
                        po.getDocumentDate(),
                        expectedText,
                        String.format("%.2f", po.getTotalAmount()),
                        po.getStatus()
                });
            }

            HashMap<String, Integer> counts = purchaseManager.countOrdersByStatus();
            summaryLabel.setText(String.format(
                    "Showing %d order(s)  |  Pending: %d  |  Ordered: %d  |  Partial: %d  |  Received: %d  |  Cancelled: %d",
                    currentList.size(),
                    counts.getOrDefault("PENDING", 0),
                    counts.getOrDefault("ORDERED", 0),
                    counts.getOrDefault("PARTIAL", 0),
                    counts.getOrDefault("RECEIVED", 0),
                    counts.getOrDefault("CANCELLED", 0)
            ));

            selectedOrder = null;
            detailsArea.setText("");
            itemsTableModel.setRowCount(0);
            statusBanner.setText("Select a purchase order to inspect.");
            statusBanner.setForeground(Color.DARK_GRAY);
            updateActionButtons(null);
        } catch (AccessDeniedException | SQLException ex) {
            showError(ex.getMessage());
        }
    }

    private void showSelectedOrderDetails() {
        int row = poTable.getSelectedRow();
        if (row < 0 || row >= currentList.size()) {
            selectedOrder = null;
            updateActionButtons(null);
            return;
        }

        selectedOrder = currentList.get(row);
        if (selectedOrder.isOverdue()) {
            statusBanner.setText("OVERDUE ORDER - Expected delivery was " + selectedOrder.getExpectedDate());
            statusBanner.setForeground(new Color(180, 40, 40));
        } else if ("RECEIVED".equals(selectedOrder.getStatus())) {
            statusBanner.setText("COMPLETED - All ordered stock has been received into inventory.");
            statusBanner.setForeground(new Color(22, 120, 60));
        } else if ("PARTIAL".equals(selectedOrder.getStatus())) {
            statusBanner.setText("PARTIAL DELIVERY - " + selectedOrder.getTotalRemainingUnits()
                    + " unit(s) still pending delivery.");
            statusBanner.setForeground(new Color(175, 100, 10));
        } else if ("CANCELLED".equals(selectedOrder.getStatus())) {
            statusBanner.setText("CANCELLED ORDER");
            statusBanner.setForeground(Color.GRAY);
        } else {
            statusBanner.setText(selectedOrder.getDocumentSummary());
            statusBanner.setForeground(new Color(22, 90, 130));
        }

        StringBuilder sb = new StringBuilder();
        sb.append("PO Number    : ").append(selectedOrder.getDocumentNo()).append("\n");
        sb.append("Supplier     : ").append(selectedOrder.getSupplierName()).append("\n");
        sb.append("Order Date   : ").append(selectedOrder.getDocumentDate())
                .append("   |   Expected: ")
                .append(selectedOrder.getExpectedDate() != null ? selectedOrder.getExpectedDate() : "-")
                .append("\n");
        sb.append("Status       : ").append(selectedOrder.getStatus())
                .append("   |   Total: LKR ").append(String.format("%.2f", selectedOrder.getTotalAmount()))
                .append("\n");
        sb.append("Created By   : ").append(selectedOrder.getCreatedBy());
        if (selectedOrder.getApprovedBy() != null && !selectedOrder.getApprovedBy().isEmpty()) {
            sb.append("   |   Approved By: ").append(selectedOrder.getApprovedBy());
            if (selectedOrder.getApprovedAt() != null) {
                sb.append(" (").append(selectedOrder.getApprovedAt().format(TIME_FORMAT)).append(")");
            }
        }
        if (!selectedOrder.getNotes().isEmpty()) {
            sb.append("\nNotes        : ").append(selectedOrder.getNotes());
        }
        detailsArea.setText(sb.toString());

        itemsTableModel.setRowCount(0);
        for (PurchaseOrderItem item : selectedOrder.getItems()) {
            itemsTableModel.addRow(new Object[] {
                    item.getMedicineCode(),
                    item.getMedicineName(),
                    item.getOrderedQty(),
                    item.getReceivedQty(),
                    item.getRemainingQty(),
                    String.format("%.2f", item.getUnitCost()),
                    String.format("%.2f", item.getLineTotal())
            });
        }

        updateActionButtons(selectedOrder);
    }

    private void updateActionButtons(PurchaseOrder po) {
        if (po == null) {
            approveBtn.setEnabled(false);
            receiveBtn.setEnabled(false);
            cancelBtn.setEnabled(false);
            deleteBtn.setEnabled(false);
            exportBtn.setEnabled(false);
            return;
        }
        approveBtn.setEnabled(po.canApprove());
        receiveBtn.setEnabled(po.canReceiveStock());
        cancelBtn.setEnabled(po.canCancel());
        deleteBtn.setEnabled(po.canDelete());
        exportBtn.setEnabled(true);
    }

    private void handleApproveOrder() {
        if (selectedOrder == null) {
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(
                this,
                "Approve purchase order " + selectedOrder.getDocumentNo() + " and mark as ORDERED?",
                "Approve Purchase Order",
                JOptionPane.YES_NO_OPTION
        );
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            purchaseManager.approvePurchaseOrder(selectedOrder.getDocumentId());
            JOptionPane.showMessageDialog(this, "Purchase order approved and marked ORDERED.");
            loadOrders();
        } catch (AccessDeniedException | InvalidPurchaseStateException | SQLException ex) {
            showError(ex.getMessage());
        }
    }

    private void handleGoToReceive() {
        if (selectedOrder == null || !selectedOrder.canReceiveStock()) {
            return;
        }
        if (onReceiveStockRequested != null) {
            onReceiveStockRequested.accept(selectedOrder.getDocumentId());
        }
    }

    private void handleCancelOrder() {
        if (selectedOrder == null) {
            return;
        }
        String reason = JOptionPane.showInputDialog(
                this,
                "Enter reason for cancelling " + selectedOrder.getDocumentNo() + ":",
                "Cancel Purchase Order",
                JOptionPane.QUESTION_MESSAGE
        );
        if (reason == null) {
            return;
        }

        try {
            purchaseManager.cancelPurchaseOrder(selectedOrder.getDocumentId(), reason);
            JOptionPane.showMessageDialog(this, "Purchase order cancelled.");
            loadOrders();
        } catch (AccessDeniedException | InvalidInputException | InvalidPurchaseStateException | SQLException ex) {
            showError(ex.getMessage());
        }
    }

    private void handleDeleteOrder() {
        if (selectedOrder == null) {
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(
                this,
                "Permanently delete purchase order " + selectedOrder.getDocumentNo() + "?",
                "Confirm Delete",
                JOptionPane.YES_NO_OPTION
        );
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            purchaseManager.deletePurchaseOrder(selectedOrder.getDocumentId());
            JOptionPane.showMessageDialog(this, "Purchase order deleted.");
            loadOrders();
        } catch (AccessDeniedException | InvalidPurchaseStateException | SQLException ex) {
            showError(ex.getMessage());
        }
    }

    private void handleExportOrder() {
        if (selectedOrder == null) {
            return;
        }
        try {
            String path = purchaseManager.exportPurchaseOrderSlip(selectedOrder.getDocumentId());
            JOptionPane.showMessageDialog(this, "Purchase order slip exported to:\n" + path);
        } catch (AccessDeniedException | InvalidInputException | SQLException | IOException ex) {
            showError(ex.getMessage());
        }
    }

    private void showLowStockDialog() {
        try {
            ArrayList<Medicine> lowStock = inventoryManager.findMedicines("", null, "LOW_STOCK");
            if (lowStock.isEmpty()) {
                JOptionPane.showMessageDialog(this, "All active medicines are currently above reorder levels.");
                return;
            }
            StringBuilder sb = new StringBuilder("Medicines at or below reorder level:\n\n");
            for (Medicine m : lowStock) {
                sb.append(String.format("- %s | %s (%s) : Saleable = %d, Reorder Level = %d%n",
                        m.getMedicineCode(), m.getName(), m.getStrength(),
                        m.getSaleableStock(), m.getReorderLevel()));
            }
            JTextArea area = new JTextArea(sb.toString(), 12, 54);
            area.setEditable(false);
            JOptionPane.showMessageDialog(this, new JScrollPane(area),
                    "Low-Stock Medicines", JOptionPane.INFORMATION_MESSAGE);
        } catch (AccessDeniedException | SQLException ex) {
            showError(ex.getMessage());
        }
    }

    private void openCreateOrderDialog() {
        Window parent = SwingUtilities.getWindowAncestor(this);
        CreateOrderDialog dialog = new CreateOrderDialog(parent);
        dialog.setVisible(true);
        if (dialog.isCreated()) {
            loadOrders();
        }
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Notice", JOptionPane.WARNING_MESSAGE);
    }

    private static class SupplierChoice {
        final int supplierId;
        final String label;

        SupplierChoice(int supplierId, String label) {
            this.supplierId = supplierId;
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    // Modal dialog to create a new purchase order with multiple medicine line items
    private class CreateOrderDialog extends JDialog {

        private final JTextField poNumberField = new JTextField();
        private final JComboBox<Supplier> supplierBox = new JComboBox<>();
        private final JTextField orderDateField = new JTextField(LocalDate.now().toString());
        private final JTextField expectedDateField = new JTextField(LocalDate.now().plusDays(7).toString());
        private final JTextField notesField = new JTextField();

        private final JComboBox<Medicine> medicineBox = new JComboBox<>();
        private final JTextField qtyField = new JTextField("50", 6);
        private final JTextField unitCostField = new JTextField("15.00", 7);

        private final DefaultTableModel cartModel = new DefaultTableModel(
                new String[] { "Code", "Medicine", "Ordered Qty", "Unit Cost (LKR)", "Line Total (LKR)" }, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        private final JTable cartTable = new JTable(cartModel);
        private final JLabel totalLabel = new JLabel("Total Order Amount: LKR 0.00");

        private final ArrayList<PurchaseOrderItem> cartItems = new ArrayList<>();
        private boolean created = false;

        CreateOrderDialog(Window parent) {
            super(parent, "Create New Purchase Order", ModalityType.APPLICATION_MODAL);
            setSize(760, 560);
            setLocationRelativeTo(parent);

            loadChoices();
            buildDialogLayout();
        }

        boolean isCreated() {
            return created;
        }

        private void loadChoices() {
            try {
                poNumberField.setText(purchaseManager.generateNextPoNumber());
                for (Supplier s : supplierManager.getActiveSuppliers()) {
                    supplierBox.addItem(s);
                }
                for (Medicine m : inventoryManager.findMedicines("", null, "ACTIVE")) {
                    medicineBox.addItem(m);
                }
            } catch (AccessDeniedException | SQLException ex) {
                showError(ex.getMessage());
            }
        }

        private void buildDialogLayout() {
            JPanel root = new JPanel(new BorderLayout(10, 10));
            root.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));

            // Header fields
            JPanel headerPanel = new JPanel(new GridLayout(3, 4, 8, 6));
            headerPanel.setBorder(BorderFactory.createTitledBorder("Order Details"));
            headerPanel.add(new JLabel("PO Number:*"));
            headerPanel.add(poNumberField);
            headerPanel.add(new JLabel("Supplier:*"));
            headerPanel.add(supplierBox);

            headerPanel.add(new JLabel("Order Date (yyyy-MM-dd):*"));
            headerPanel.add(orderDateField);
            headerPanel.add(new JLabel("Expected Date (yyyy-MM-dd):"));
            headerPanel.add(expectedDateField);

            headerPanel.add(new JLabel("Notes:"));
            headerPanel.add(notesField);
            headerPanel.add(new JLabel(" "));
            JButton loadLowStockBtn = new JButton("Add Low-Stock Items");
            loadLowStockBtn.addActionListener(e -> addLowStockSuggestions());
            headerPanel.add(loadLowStockBtn);

            // Item picker + cart table
            JPanel centerPanel = new JPanel(new BorderLayout(8, 8));
            JPanel pickerBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
            pickerBar.setBorder(BorderFactory.createTitledBorder("Add Medicine Line Item"));
            pickerBar.add(new JLabel("Medicine:"));
            pickerBar.add(medicineBox);
            pickerBar.add(new JLabel("Qty:"));
            pickerBar.add(qtyField);
            pickerBar.add(new JLabel("Unit Cost:"));
            pickerBar.add(unitCostField);

            JButton addItemBtn = new JButton("Add Item");
            JButton removeItemBtn = new JButton("Remove Selected");
            addItemBtn.addActionListener(e -> handleAddCartItem());
            removeItemBtn.addActionListener(e -> handleRemoveCartItem());

            pickerBar.add(addItemBtn);
            pickerBar.add(removeItemBtn);

            cartTable.setRowHeight(22);
            centerPanel.add(pickerBar, BorderLayout.NORTH);
            centerPanel.add(new JScrollPane(cartTable), BorderLayout.CENTER);

            // Footer
            JPanel footer = new JPanel(new BorderLayout());
            totalLabel.setFont(new Font("SansSerif", Font.BOLD, 13));
            JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
            JButton saveBtn = new JButton("Create Purchase Order");
            JButton cancelBtn = new JButton("Cancel");

            saveBtn.addActionListener(e -> handleSaveOrder());
            cancelBtn.addActionListener(e -> dispose());

            btns.add(saveBtn);
            btns.add(cancelBtn);

            footer.add(totalLabel, BorderLayout.WEST);
            footer.add(btns, BorderLayout.EAST);

            root.add(headerPanel, BorderLayout.NORTH);
            root.add(centerPanel, BorderLayout.CENTER);
            root.add(footer, BorderLayout.SOUTH);

            add(root);
        }

        private void addLowStockSuggestions() {
            try {
                ArrayList<Medicine> lowStock = inventoryManager.findMedicines("", null, "LOW_STOCK");
                if (lowStock.isEmpty()) {
                    JOptionPane.showMessageDialog(this, "No low-stock medicines found.");
                    return;
                }
                int added = 0;
                for (Medicine med : lowStock) {
                    if (findCartItemByMedicineId(med.getMedicineId()) != null) {
                        continue;
                    }
                    int suggestQty = Math.max(20, (med.getReorderLevel() * 2) - med.getSaleableStock());
                    double estCost = Math.max(1.00, Math.round(med.getSellingPrice() * 0.70 * 100.0) / 100.0);
                    cartItems.add(new PurchaseOrderItem(
                            med.getMedicineId(),
                            med.getMedicineCode(),
                            med.getName() + " (" + med.getStrength() + ")",
                            suggestQty,
                            estCost
                    ));
                    added++;
                }
                refreshCartTable();
                JOptionPane.showMessageDialog(this,
                        added + " low-stock item(s) added with estimated cost (70% of selling price). Review before saving.");
            } catch (AccessDeniedException | SQLException ex) {
                showError(ex.getMessage());
            }
        }

        private void handleAddCartItem() {
            Medicine med = (Medicine) medicineBox.getSelectedItem();
            if (med == null) {
                showError("Select an active medicine.");
                return;
            }
            try {
                int qty = PurchaseCheck.checkPositiveInt(qtyField.getText(), "Order quantity");
                double unitCost = PurchaseCheck.checkUnitCost(unitCostField.getText());

                PurchaseOrderItem existing = findCartItemByMedicineId(med.getMedicineId());
                if (existing != null) {
                    existing.setOrderedQty(existing.getOrderedQty() + qty);
                    existing.setUnitCost(unitCost);
                } else {
                    cartItems.add(new PurchaseOrderItem(
                            med.getMedicineId(),
                            med.getMedicineCode(),
                            med.getName() + " (" + med.getStrength() + ")",
                            qty,
                            unitCost
                    ));
                }
                refreshCartTable();
            } catch (InvalidInputException ex) {
                showError(ex.getMessage());
            }
        }

        private void handleRemoveCartItem() {
            int row = cartTable.getSelectedRow();
            if (row < 0 || row >= cartItems.size()) {
                showError("Select a line item to remove.");
                return;
            }
            cartItems.remove(row);
            refreshCartTable();
        }

        private PurchaseOrderItem findCartItemByMedicineId(int medicineId) {
            for (PurchaseOrderItem item : cartItems) {
                if (item.getMedicineId() == medicineId) {
                    return item;
                }
            }
            return null;
        }

        private void refreshCartTable() {
            cartModel.setRowCount(0);
            double total = 0.0;
            for (PurchaseOrderItem item : cartItems) {
                total += item.getLineTotal();
                cartModel.addRow(new Object[] {
                        item.getMedicineCode(),
                        item.getMedicineName(),
                        item.getOrderedQty(),
                        String.format("%.2f", item.getUnitCost()),
                        String.format("%.2f", item.getLineTotal())
                });
            }
            totalLabel.setText(String.format("Total Order Amount: LKR %.2f", total));
        }

        private void handleSaveOrder() {
            Supplier supplier = (Supplier) supplierBox.getSelectedItem();
            if (supplier == null) {
                showError("No active supplier available. Add or activate a supplier first.");
                return;
            }

            try {
                PurchaseOrder po = purchaseManager.createPurchaseOrder(
                        poNumberField.getText(),
                        supplier.getSupplierId(),
                        orderDateField.getText(),
                        expectedDateField.getText(),
                        notesField.getText(),
                        cartItems
                );
                created = true;
                JOptionPane.showMessageDialog(this,
                        "Purchase order " + po.getDocumentNo() + " created (Status: PENDING).");
                dispose();
            } catch (AccessDeniedException | InvalidInputException | DuplicatePurchaseOrderException | SQLException ex) {
                showError(ex.getMessage());
            }
        }
    }
}
