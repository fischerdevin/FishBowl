package com.fishbowl.spending.auth;

import com.fishbowl.spending.common.FieldException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class PasswordService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    PasswordService(UserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public void change(Long userId, String currentPassword, String newPassword) {
        User user = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        if (user.isPasswordLocked()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This account's password can't be changed");
        }
        // Not a 401, which would tell the app that the session has ended.
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new FieldException(HttpStatus.BAD_REQUEST, "currentPassword", "That isn't your current password");
        }
        if (newPassword.equals(currentPassword)) {
            throw new FieldException(
                    HttpStatus.BAD_REQUEST, "newPassword", "Choose a password that's different from your current one");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
    }
}
