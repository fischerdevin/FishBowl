package com.fishbowl.spending.auth;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String passwordHash;

    /** Set for shared accounts whose password must stay the same. */
    @Column(nullable = false)
    private boolean passwordLocked;

    /** The key of the profile picture, or null for initials. */
    private String avatar;

    protected User() {
    }

    public User(String email, String passwordHash, String avatar) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.avatar = avatar;
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getAvatar() {
        return avatar;
    }

    public boolean isPasswordLocked() {
        return passwordLocked;
    }
}
