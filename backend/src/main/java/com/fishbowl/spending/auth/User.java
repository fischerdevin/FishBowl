package com.fishbowl.spending.auth;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    /** Null for someone who only signs in with Google. */
    private String passwordHash;

    /** Null until the user confirms the address. */
    private Instant emailVerifiedAt;

    /** Google's permanent id for the user, or null if Google isn't connected. */
    @Column(unique = true)
    private String googleSubject;

    /** Set for shared accounts whose password must stay the same. */
    @Column(nullable = false)
    private boolean passwordLocked;

    /** The name to show and to log in with, or null if the user hasn't chosen one. */
    private String username;

    /** The key of the profile picture, or null for initials. */
    private String avatar;

    protected User() {
    }

    public User(String email, String username, String passwordHash, String avatar) {
        this.email = email;
        this.username = username;
        this.passwordHash = passwordHash;
        this.avatar = avatar;
    }

    /** An account without a password. Google has already confirmed the address. */
    static User fromGoogle(String email, String googleSubject) {
        User user = new User(email, null, null, null);
        user.googleSubject = googleSubject;
        user.emailVerifiedAt = Instant.now();
        return user;
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    void setEmail(String email) {
        this.email = email;
    }

    public boolean isEmailVerified() {
        return emailVerifiedAt != null;
    }

    void setEmailVerified() {
        emailVerifiedAt = Instant.now();
    }

    public String getGoogleSubject() {
        return googleSubject;
    }

    void setGoogleSubject(String googleSubject) {
        this.googleSubject = googleSubject;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getUsername() {
        return username;
    }

    public String getAvatar() {
        return avatar;
    }

    public boolean isPasswordLocked() {
        return passwordLocked;
    }
}
