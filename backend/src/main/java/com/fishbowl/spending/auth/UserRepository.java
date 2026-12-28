package com.fishbowl.spending.auth;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    /** Whatever its capital letters, like the index that keeps usernames unique. */
    @Query("select u from User u where lower(u.username) = lower(:username)")
    Optional<User> findByUsername(String username);

    /** Finds the account for what someone typed to log in. Usernames can't contain an @. */
    default Optional<User> findByLogin(String login) {
        return login.contains("@") ? findByEmail(SecurityConfig.normalizeEmail(login)) : findByUsername(login.strip());
    }

    Optional<User> findByGoogleSubject(String googleSubject);

    /** Without loading the user, so that {@link #lockById} still reads the latest row. */
    @Query("select u.id from User u where u.email = :email")
    Optional<Long> findIdByEmail(String email);

    /**
     * Waits for other changes to how this account is signed in to. Call it before loading the user in any other way,
     * or it returns the copy from before the wait.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> lockById(Long id);

    /** The same, refusing shared accounts, whose sign-in details must stay as they are. */
    default User lockUnlessPasswordLocked(Long id) {
        User user = lockById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        if (user.isPasswordLocked()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This account's sign-in details can't be changed");
        }
        return user;
    }

    /** Updates nothing else, so it can't undo a password change made at the same time. */
    @Modifying
    @Transactional
    @Query("update User u set u.avatar = :avatar where u.id = :id")
    void setAvatar(Long id, String avatar);

    /** Updates nothing else, for the same reason. */
    @Modifying
    @Transactional
    @Query("update User u set u.username = :username where u.id = :id")
    void setUsername(Long id, String username);
}
