package com.pharmacare.ui;

import com.pharmacare.exception.DatabaseOperationException;
import com.pharmacare.exception.InvalidInputException;
import com.pharmacare.exception.UnauthorizedAccessException;
import com.pharmacare.model.user.User;
import com.pharmacare.service.AuthService;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingConstants;

public class LoginFrame extends JFrame {
    private final AuthService authService;
    private final JTextField usernameField;
    private final JPasswordField passwordField;
    private final JLabel statusLabel;

    public LoginFrame() {
        this.authService = new AuthService();

        setTitle("PharmaCare — Login");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(420, 290);
        setLocationRelativeTo(null);
        setResizable(false);

        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBorder(BorderFactory.createEmptyBorder(20, 25, 20, 25));

        JLabel title = new JLabel("PharmaCare Management System", SwingConstants.CENTER);
        title.setFont(new Font("SansSerif", Font.BOLD, 18));
        root.add(title, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        gbc.gridx = 0; gbc.gridy = 0; gbc.weightx = 0.3;
        form.add(new JLabel("Username:"), gbc);

        usernameField = new JTextField(18);
        gbc.gridx = 1; gbc.weightx = 0.7;
        form.add(usernameField, gbc);

        gbc.gridx = 0; gbc.gridy = 1; gbc.weightx = 0.3;
        form.add(new JLabel("Password:"), gbc);

        passwordField = new JPasswordField(18);
        gbc.gridx = 1; gbc.weightx = 0.7;
        form.add(passwordField, gbc);

        JButton loginButton = new JButton("Sign In");
        loginButton.addActionListener(e -> handleLogin());
        gbc.gridx = 1; gbc.gridy = 2; gbc.anchor = GridBagConstraints.EAST;
        form.add(loginButton, gbc);

        getRootPane().setDefaultButton(loginButton);
        root.add(form, BorderLayout.CENTER);

        statusLabel = new JLabel(" ", SwingConstants.CENTER);
        statusLabel.setForeground(new Color(180, 30, 30));
        root.add(statusLabel, BorderLayout.SOUTH);

        setContentPane(root);
    }

    private void handleLogin() {
        String username = usernameField.getText();
        String password = new String(passwordField.getPassword());
        try {
            User loggedInUser = authService.login(username, password);
            MainDashboardFrame dashboard = new MainDashboardFrame(loggedInUser);
            dashboard.setVisible(true);
            dispose();
        } catch (InvalidInputException | UnauthorizedAccessException ex) {
            statusLabel.setText(ex.getMessage());
        } catch (DatabaseOperationException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(),
                "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}