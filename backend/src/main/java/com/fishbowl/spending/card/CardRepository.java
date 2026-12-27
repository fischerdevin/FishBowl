package com.fishbowl.spending.card;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface CardRepository extends JpaRepository<Card, Long> {

    /** Locks the card, so that its type can't change while an expense is being saved with it. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Card> findByIdAndUserId(Long id, Long userId);

    @Query("select c from Card c where c.userId = :userId and lower(c.name) = lower(:name)")
    Optional<Card> findByName(Long userId, String name);

    @Query("select count(t) > 0 from Transaction t where t.card.id = :id")
    boolean isUsed(Long id);

    /** The user's cards by name. Removed ones are included while expenses still use them. */
    @Query("""
            select new com.fishbowl.spending.card.CardResponse(c.id, c.name, c.type, c.removed, count(t) > 0)
            from Card c left join Transaction t on t.card = c
            where c.userId = :userId
            group by c.id, c.name, c.type, c.removed
            having c.removed = false or count(t) > 0
            order by lower(c.name)
            """)
    List<CardResponse> list(Long userId);
}
