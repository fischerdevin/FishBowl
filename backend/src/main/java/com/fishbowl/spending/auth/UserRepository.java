package com.fishbowl.spending.auth;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    /** Updates nothing else, so it can't undo a password change made at the same time. */
    @Modifying
    @Transactional
    @Query("update User u set u.avatar = :avatar where u.id = :id")
    void setAvatar(Long id, String avatar);
}
