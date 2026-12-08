package com.pharmacare.service;

import com.pharmacare.config.PasswordUtil;
import com.pharmacare.dao.UserDAO;
import com.pharmacare.exception.DatabaseOperationException;
import com.pharmacare.exception.InvalidInputException;
import com.pharmacare.exception.UnauthorizedAccessException;
import com.pharmacare.model.user.User;

public class AuthService {
    private final UserDAO userDAO;

    public AuthService() {
        this.userDAO = new UserDAO();
    }

    public User login(String username, String rawPassword)
            throws InvalidInputException, UnauthorizedAccessException, DatabaseOperationException {
        if (username == null || username.trim().isEmpty()) {
            throw new InvalidInputException("Username is required.");
        }
        if (rawPassword == null || rawPassword.isEmpty()) {
            throw new InvalidInputException("Password is required.");
        }

        User user = userDAO.findByUsername(username.trim());
        if (user == null) {
            throw new UnauthorizedAccessException("Invalid username or password.");
        }
        if (!user.isActive()) {
            throw new UnauthorizedAccessException("This account has been deactivated. Contact an Admin.");
        }

        String hashedInput = PasswordUtil.hashPassword(rawPassword);
        if (!hashedInput.equals(user.getPasswordHash())) {
            throw new UnauthorizedAccessException("Invalid username or password.");
        }
        return user;
    }

    public void requireAccess(User user, String moduleName) throws UnauthorizedAccessException {
        if (user == null || !user.canAccess(moduleName)) {
            throw new UnauthorizedAccessException(
                "Access denied: your role cannot access '" + moduleName + "'.");
        }
    }
}