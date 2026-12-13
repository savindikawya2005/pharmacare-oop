package pharmacy.ui;

import pharmacy.auth.UserManager;
import pharmacy.error.InvalidInputException;
import pharmacy.model.User;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.sql.SQLException;

// Swing login screen for the Pharmacy Management System.
public class LoginWindow extends JFrame {

    private final JTextField usernameField = new JTextField(18);
    private final JPasswordField passwordField = new JPasswordField(18);
    private final JCheckBox showPasswordBox = new JCheckBox("Show password");
    private final JButton loginButton = new JButton("Sign In");
    private final UserManager userManager = new UserManager();

    public LoginWindow() {
        setTitle("Pharmacy Management System - Login");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(420, 300);
        setLocationRelativeTo(null);
        setResizable(false);

        buildLayout();
        wireEvents();
    }

    private void buildLayout() {
        JPanel wrapper = new JPanel(new BorderLayout(10, 12));
        wrapper.setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));

        // Header
        JPanel header = new JPanel(new BorderLayout());
        JLabel title = new JLabel("Pharmacy Management System", JLabel.CENTER);
        title.setFont(new Font("SansSerif", Font.BOLD, 18));
        title.setForeground(new Color(22, 90, 130));

        JLabel subtitle = new JLabel("Sign in with your staff account", JLabel.CENTER);
        subtitle.setForeground(Color.DARK_GRAY);

        header.add(title, BorderLayout.NORTH);
        header.add(subtitle, BorderLayout.SOUTH);

        // Form fields
        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;

        gbc.gridx = 0;
        gbc.gridy = 0;
        form.add(new JLabel("Username:"), gbc);

        gbc.gridx = 1;
        form.add(usernameField, gbc);

        gbc.gridx = 0;
        gbc.gridy = 1;
        form.add(new JLabel("Password:"), gbc);

        gbc.gridx = 1;
        form.add(passwordField, gbc);

        gbc.gridx = 1;
        gbc.gridy = 2;
        form.add(showPasswordBox, gbc);

        // Login button
        JPanel footer = new JPanel();
        loginButton.setFont(new Font("SansSerif", Font.BOLD, 13));
        footer.add(loginButton);

        wrapper.add(header, BorderLayout.NORTH);
        wrapper.add(form, BorderLayout.CENTER);
        wrapper.add(footer, BorderLayout.SOUTH);

        add(wrapper);
        getRootPane().setDefaultButton(loginButton);
    }

    private void wireEvents() {
        char defaultEcho = passwordField.getEchoChar();

        showPasswordBox.addActionListener(e -> {
            passwordField.setEchoChar(showPasswordBox.isSelected() ? (char) 0 : defaultEcho);
        });

        loginButton.addActionListener(e -> handleLogin());
    }

    private void handleLogin() {
        String username = usernameField.getText();
        String password = new String(passwordField.getPassword());

        try {
            User loggedIn = userManager.login(username, password);
            new DashboardWindow(loggedIn).setVisible(true);
            dispose();
        } catch (InvalidInputException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Login Failed", JOptionPane.WARNING_MESSAGE);
            passwordField.setText("");
            passwordField.requestFocus();
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(
                    this,
                    "Database connection error:\n" + ex.getMessage()
                    +"\n\nMake sure MySQL (XAMPP) is running and pharmacy_user exists.",
                    "Database Error",
                    JOptionPane.ERROR_MESSAGE);
        }
    }
}
