package pharmacy.ui;

import pharmacy.prescription.CustomerManager;
import pharmacy.prescription.PrescriptionManager;

import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JTabbedPane;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;

// Main window for Member 4: Customer Profiles, Prescription Verification, and Customer History.
public class CustomerPrescriptionWindow extends JDialog {

    private final CustomerManager customerManager = new CustomerManager();
    private final PrescriptionManager prescriptionManager = new PrescriptionManager();

    private final JTabbedPane tabbedPane = new JTabbedPane();
    private CustomerPanel customerPanel;
    private PrescriptionVerifyPanel verifyPanel;
    private CustomerHistoryPanel historyPanel;

    public CustomerPrescriptionWindow(JFrame parent) {
        super(parent, "Customer & Prescription Management", true);
        setSize(1020, 650);
        setLocationRelativeTo(parent);

        buildLayout();
    }

    private void buildLayout() {
        customerPanel = new CustomerPanel(customerManager);
        verifyPanel = new PrescriptionVerifyPanel(customerManager, prescriptionManager);
        historyPanel = new CustomerHistoryPanel(customerManager, prescriptionManager);

        tabbedPane.addTab("Customer Profiles", customerPanel);
        tabbedPane.addTab("Prescriptions & Verification", verifyPanel);
        tabbedPane.addTab("Customer History", historyPanel);

        // Reload data automatically whenever the user switches tabs
        tabbedPane.addChangeListener(new ChangeListener() {
            @Override
            public void stateChanged(ChangeEvent e) {
                int index = tabbedPane.getSelectedIndex();
                if (index == 0) {
                    customerPanel.loadCustomers();
                } else if (index == 1) {
                    verifyPanel.loadPrescriptions();
                } else if (index == 2) {
                    historyPanel.reloadCustomers();
                }
            }
        });

        add(tabbedPane);
    }
}
