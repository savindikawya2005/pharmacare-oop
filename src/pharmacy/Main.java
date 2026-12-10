package pharmacy;

import pharmacy.ui.LoginWindow;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

// Entry point for the Pharmacy Management System.
public class Main {

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }

        SwingUtilities.invokeLater(() -> new LoginWindow().setVisible(true));
    }
}
