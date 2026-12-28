package com.fishbowl.spending.auth;

/**
 * The signed-in user, as the web app sees them.
 *
 * @param username the name to show, or null if the user hasn't chosen one
 * @param pendingEmail a new address that replaces {@code email} once it's confirmed, or null
 * @param hasPassword false for someone who only signs in with Google
 */
public record UserResponse(Long id, String email, String username, boolean emailVerified, String pendingEmail, boolean hasPassword,
        boolean passwordLocked, boolean googleConnected, String avatar) {
}
