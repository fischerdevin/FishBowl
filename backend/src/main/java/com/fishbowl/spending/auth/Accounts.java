package com.fishbowl.spending.auth;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Reads the signed-in user again, because the copy in the session is as old as the login. */
@Component
class Accounts {

    private final UserRepository users;
    private final EmailLinks links;

    Accounts(UserRepository users, EmailLinks links) {
        this.users = users;
        this.links = links;
    }

    UserResponse get(long userId) {
        User user = users.findById(userId).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        return new UserResponse(user.getId(), user.getEmail(), user.getUsername(), user.isEmailVerified(),
                links.pendingEmail(user).orElse(null), user.getPasswordHash() != null, user.isPasswordLocked(),
                user.getGoogleSubject() != null, user.getAvatar());
    }
}
