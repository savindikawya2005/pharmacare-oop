package pharmacy.ui;

import pharmacy.error.AccessDeniedException;
import pharmacy.error.DuplicatePurchaseOrderException;
import pharmacy.error.InvalidInputException;
import pharmacy.error.InvalidPurchaseStateException;
import pharmacy.model.PurchaseOrder;
import pharmacy.model.PurchaseOrderItem;
import pharmacy.model.StockReceipt;
import pharmacy.model.StockReceiptItem;
import pharmacy.supplier.PurchaseCheck;
import pharmacy.supplier.PurchaseManager;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;

// Tab 3: Receive delivered stock against open Purchase Orders (GRN) and update inventory batches.
public class StockReceiptPanel extends JPanel {

    private final PurchaseManager purchaseManager;
    private final Runnable onStockReceived;

    // Receipt header controls
    private final JComboBox<PurchaseOrder> openPoBox = new JComboBox<>();
    private final JTextField receiptNoField = new JTextField();
    private final JTextField receivedDateField = new JTextField(LocalDate.now().toString());
    private final JTextField invoiceNoField = new JTextField();
    private final JTextField notesField = new JTextField();
    private final JLabel poSummaryLabel = new JLabel("Select an ORDERED or PARTIAL purchase order to receive stock.");

    // Editable receive lines table
    private final DefaultTableModel receiveModel = new DefaultTableModel(
            new String[] { "PO Item ID", "Medicine", "Ordered", "Already Recv", "Remaining",
                    "Receive Now", "Batch No", "Expiry (yyyy-MM-dd)", "Unit Cost" }, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return column == 5 || column == 6 || column == 7;
        }
    };
    private final JTable receiveTable = new JTable(receiveModel);
    private final JButton confirmBtn = new JButton("Confirm Stock Receipt & Update Inventory");

    // Recent GRNs table
    private final DefaultTableModel historyModel = new DefaultTableModel(
            new String[] { "ID", "Receipt No", "PO Number", "Supplier", "Received Date",
                    "Supplier Inv", "Units", "Total Value (LKR)", "Received By" }, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable historyTable = new JTable(historyModel);

    private PurchaseOrder activeOrder = null;
    private ArrayList<PurchaseOrderItem> receivableItems = new ArrayList<>();
    private ArrayList<StockReceipt> receiptHistory = new ArrayList<>();
    private boolean updatingCombo = false;

    public StockReceiptPanel(PurchaseManager purchaseManager, Runnable onStockReceived) {
        this.purchaseManager = purchaseManager;
        this.onStockReceived = onStockReceived;

        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        buildLayout();
        reloadData(null);
    }

    private void buildLayout() {
        // Top half: Record new stock receipt
        JPanel topSection = new JPanel(new BorderLayout(8, 8));
        topSection.setBorder(BorderFactory.createTitledBorder("Receive Delivery (Goods Received Note)"));

        JPanel formGrid = new JPanel(new GridLayout(3, 4, 8, 6));
        formGrid.add(new JLabel("Open Purchase Order:*"));
        formGrid.add(openPoBox);
        formGrid.add(new JLabel("Receipt No (GRN):*"));
        formGrid.add(receiptNoField);

        formGrid.add(new JLabel("Received Date (yyyy-MM-dd):*"));
        formGrid.add(receivedDateField);
        formGrid.add(new JLabel("Supplier Invoice No:"));
        formGrid.add(invoiceNoField);

        formGrid.add(new JLabel("Notes:"));
        formGrid.add(notesField);
        formGrid.add(new JLabel(" "));
        JButton refreshBtn = new JButton("Refresh Open POs");
        refreshBtn.addActionListener(e -> reloadData(null));
        formGrid.add(refreshBtn);

        openPoBox.addActionListener(e -> {
            if (!updatingCombo) {
                populateOrderLines((PurchaseOrder) openPoBox.getSelectedItem());
            }
        });

        JPanel headerWrap = new JPanel(new BorderLayout(4, 4));
        headerWrap.add(formGrid, BorderLayout.CENTER);
        headerWrap.add(poSummaryLabel, BorderLayout.SOUTH);

        receiveTable.setRowHeight(24);
        JScrollPane receiveScroll = new JScrollPane(receiveTable);

        JPanel confirmBar = new JPanel(new BorderLayout());
        confirmBar.add(new JLabel("Tip: Edit 'Receive Now' (0 to skip a line), 'Batch No', and 'Expiry (yyyy-MM-dd)' directly in the table."),
                BorderLayout.WEST);
        confirmBtn.addActionListener(e -> handleConfirmReceipt());
        confirmBar.add(confirmBtn, BorderLayout.EAST);

        topSection.add(headerWrap, BorderLayout.NORTH);
        topSection.add(receiveScroll, BorderLayout.CENTER);
        topSection.add(confirmBar, BorderLayout.SOUTH);

        // Bottom half: Goods Received history
        JPanel bottomSection = new JPanel(new BorderLayout(6, 6));
        bottomSection.setBorder(BorderFactory.createTitledBorder("Stock Receipt History (GRNs)"));

        historyTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        historyTable.setRowHeight(23);

        JPanel historyButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        JButton viewDetailsBtn = new JButton("View Receipt Items");
        JButton exportBtn = new JButton("Export GRN Note");
        viewDetailsBtn.addActionListener(e -> handleViewReceiptDetails());
        exportBtn.addActionListener(e -> handleExportReceipt());
        historyButtons.add(viewDetailsBtn);
        historyButtons.add(exportBtn);

        bottomSection.add(new JScrollPane(historyTable), BorderLayout.CENTER);
        bottomSection.add(historyButtons, BorderLayout.SOUTH);

        JSplitPane splitPane = new JSplitPane(JSplitPane.VERTICAL_SPLIT, topSection, bottomSection);
        splitPane.setDividerLocation(340);
        splitPane.setResizeWeight(0.58);

        add(splitPane, BorderLayout.CENTER);
    }

    public void reloadData(Integer preferredPoId) {
        try {
            updatingCombo = true;
            openPoBox.removeAllItems();

            ArrayList<PurchaseOrder> openOrders = new ArrayList<>();
            for (PurchaseOrder po : purchaseManager.getAllPurchaseOrders()) {
                if (po.canReceiveStock()) {
                    openOrders.add(po);
                    openPoBox.addItem(po);
                }
            }

            if (preferredPoId != null) {
                for (int i = 0; i < openPoBox.getItemCount(); i++) {
                    if (openPoBox.getItemAt(i).getDocumentId() == preferredPoId) {
                        openPoBox.setSelectedIndex(i);
                        break;
                    }
                }
            }

            receiptNoField.setText(purchaseManager.generateNextReceiptNumber());
            receivedDateField.setText(LocalDate.now().toString());
            updatingCombo = false;

            if (openOrders.isEmpty()) {
                populateOrderLines(null);
            } else {
                populateOrderLines((PurchaseOrder) openPoBox.getSelectedItem());
            }

            loadReceiptHistory();
        } catch (AccessDeniedException | SQLException ex) {
            updatingCombo = false;
            showError(ex.getMessage());
        }
    }

    private void populateOrderLines(PurchaseOrder po) {
        activeOrder = po;
        receivableItems.clear();
        receiveModel.setRowCount(0);

        if (po == null) {
            poSummaryLabel.setText("No ORDERED or PARTIAL purchase orders available for stock receipt.");
            confirmBtn.setEnabled(false);
            return;
        }

        confirmBtn.setEnabled(true);
        poSummaryLabel.setText(String.format(
                "PO: %s  |  Supplier: %s  |  Remaining Units: %d  |  Order Status: %s",
                po.getDocumentNo(), po.getSupplierName(), po.getTotalRemainingUnits(), po.getStatus()
        ));

        String defaultExpiry = LocalDate.now().plusYears(1).toString();
        String yearSuffix = String.valueOf(LocalDate.now().getYear());

        for (PurchaseOrderItem item : po.getItems()) {
            int remaining = item.getRemainingQty();
            if (remaining <= 0) {
                continue;
            }
            receivableItems.add(item);
            String suggestedBatch = item.getMedicineCode().replaceAll("[^A-Za-z0-9]", "") + "-" + yearSuffix;

            receiveModel.addRow(new Object[] {
                    item.getPoItemId(),
                    item.getMedicineName(),
                    item.getOrderedQty(),
                    item.getReceivedQty(),
                    remaining,
                    remaining,
                    suggestedBatch,
                    defaultExpiry,
                    String.format("%.2f", item.getUnitCost())
            });
        }
    }

    private void loadReceiptHistory() {
        try {
            receiptHistory = purchaseManager.getAllStockReceipts();
            historyModel.setRowCount(0);

            for (StockReceipt sr : receiptHistory) {
                historyModel.addRow(new Object[] {
                        sr.getDocumentId(),
                        sr.getDocumentNo(),
                        sr.getPoNumber(),
                        sr.getSupplierName(),
                        sr.getDocumentDate(),
                        sr.getSupplierInvoiceNo().isEmpty() ? "-" : sr.getSupplierInvoiceNo(),
                        sr.getTotalUnits(),
                        String.format("%.2f", sr.getTotalValue()),
                        sr.getCreatedBy()
                });
            }
        } catch (AccessDeniedException | SQLException ex) {
            showError(ex.getMessage());
        }
    }

    private void handleConfirmReceipt() {
        if (activeOrder == null) {
            showError("Select an open purchase order first.");
            return;
        }
        if (receiveTable.isEditing()) {
            receiveTable.getCellEditor().stopCellEditing();
        }

        ArrayList<StockReceiptItem> itemsToReceive = new ArrayList<>();
        try {
            for (int row = 0; row < receiveModel.getRowCount(); row++) {
                PurchaseOrderItem poItem = receivableItems.get(row);
                String rawQty = String.valueOf(receiveModel.getValueAt(row, 5)).trim();
                int qty;
                try {
                    qty = Integer.parseInt(rawQty);
                } catch (NumberFormatException ex) {
                    throw new InvalidInputException(
                            "Receive Now quantity for " + poItem.getMedicineName() + " must be a whole number.");
                }

                if (qty < 0) {
                    throw new InvalidInputException(
                            "Receive Now quantity cannot be negative for " + poItem.getMedicineName() + ".");
                }
                if (qty == 0) {
                    continue; // Skip items not included in this delivery
                }
                if (qty > poItem.getRemainingQty()) {
                    throw new InvalidPurchaseStateException(
                            "Cannot receive " + qty + " units of " + poItem.getMedicineName()
                                    + " (only " + poItem.getRemainingQty() + " remaining).");
                }

                String batchNo = PurchaseCheck.checkBatchNo(String.valueOf(receiveModel.getValueAt(row, 6)));
                LocalDate expiry = PurchaseCheck.checkExpiryDateForReceipt(
                        String.valueOf(receiveModel.getValueAt(row, 7)));

                itemsToReceive.add(new StockReceiptItem(
                        poItem.getPoItemId(),
                        poItem.getMedicineId(),
                        poItem.getMedicineName(),
                        batchNo,
                        expiry,
                        qty,
                        poItem.getUnitCost()
                ));
            }

            if (itemsToReceive.isEmpty()) {
                throw new InvalidInputException("Enter a quantity greater than 0 for at least one item.");
            }

            StockReceipt receipt = purchaseManager.receiveStock(
                    receiptNoField.getText(),
                    activeOrder.getDocumentId(),
                    receivedDateField.getText(),
                    invoiceNoField.getText(),
                    notesField.getText(),
                    itemsToReceive
            );

            JOptionPane.showMessageDialog(this,
                    "Stock Receipt " + receipt.getDocumentNo() + " saved!\n"
                            + receipt.getTotalUnits() + " unit(s) added to medicine batches in inventory.");

            invoiceNoField.setText("");
            notesField.setText("");
            reloadData(null);
            if (onStockReceived != null) {
                onStockReceived.run();
            }
        } catch (AccessDeniedException | InvalidInputException | DuplicatePurchaseOrderException
                 | InvalidPurchaseStateException | SQLException ex) {
            showError(ex.getMessage());
        }
    }

    private void handleViewReceiptDetails() {
        int row = historyTable.getSelectedRow();
        if (row < 0 || row >= receiptHistory.size()) {
            showError("Select a stock receipt row from the history table first.");
            return;
        }
        StockReceipt sr = receiptHistory.get(row);
        StringBuilder sb = new StringBuilder();
        sb.append("Receipt No      : ").append(sr.getDocumentNo()).append("\n");
        sb.append("Purchase Order  : ").append(sr.getPoNumber()).append("\n");
        sb.append("Supplier        : ").append(sr.getSupplierName()).append("\n");
        sb.append("Received Date   : ").append(sr.getDocumentDate()).append("\n");
        sb.append("Supplier Inv No : ")
                .append(sr.getSupplierInvoiceNo().isEmpty() ? "-" : sr.getSupplierInvoiceNo()).append("\n");
        sb.append("Received By     : ").append(sr.getCreatedBy()).append("\n");
        if (!sr.getNotes().isEmpty()) {
            sb.append("Notes           : ").append(sr.getNotes()).append("\n");
        }
        sb.append("\nReceived Batches:\n");
        sb.append("------------------------------------------------------------\n");
        for (StockReceiptItem item : sr.getItems()) {
            sb.append(String.format("- %s | Batch: %s | Exp: %s | Qty: %d | LKR %.2f%n",
                    item.getMedicineName(), item.getBatchNo(), item.getExpiryDate(),
                    item.getReceivedQty(), item.getLineTotal()));
        }
        sb.append("------------------------------------------------------------\n");
        sb.append(String.format("Total Value: LKR %.2f", sr.getTotalValue()));

        JTextArea area = new JTextArea(sb.toString(), 14, 52);
        area.setEditable(false);
        JOptionPane.showMessageDialog(this, new JScrollPane(area),
                "Stock Receipt Details - " + sr.getDocumentNo(), JOptionPane.INFORMATION_MESSAGE);
    }

    private void handleExportReceipt() {
        int row = historyTable.getSelectedRow();
        if (row < 0 || row >= receiptHistory.size()) {
            showError("Select a stock receipt row from the history table first.");
            return;
        }
        StockReceipt sr = receiptHistory.get(row);
        try {
            String path = purchaseManager.exportStockReceiptNote(sr.getDocumentId());
            JOptionPane.showMessageDialog(this, "Goods Received Note exported to:\n" + path);
        } catch (AccessDeniedException | InvalidInputException | SQLException | IOException ex) {
            showError(ex.getMessage());
        }
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Notice", JOptionPane.WARNING_MESSAGE);
    }
}
