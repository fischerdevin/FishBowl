package com.fishbowl.spending.transaction;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface TransactionRepository
        extends JpaRepository<Transaction, Long>, JpaSpecificationExecutor<Transaction> {

    record CategoryTotal(Long categoryId, String categoryName, BigDecimal total, long count) {
    }

    record CategoryComparison(Long categoryId, String categoryName, BigDecimal currentTotal, BigDecimal previousTotal,
            BigDecimal earlierTotal) {
    }

    /** Totals for every category, leaving out days after {@code lastDay} of any month. */
    @Query("""
            select new com.fishbowl.spending.transaction.TransactionRepository$CategoryComparison(
                c.id, c.name,
                sum(case when t.date >= :monthStart then t.amount else 0 end),
                sum(case when t.date >= :previousStart and t.date < :monthStart then t.amount else 0 end),
                sum(case when t.date < :monthStart then t.amount else 0 end))
            from Category c left join Transaction t on t.category = c and t.userId = :userId
                and t.date between :start and :through
                and extract(day from t.date) <= :lastDay
            group by c.id, c.name
            order by c.name
            """)
    List<CategoryComparison> compareCategories(Long userId, LocalDate monthStart, LocalDate through,
            LocalDate previousStart, LocalDate start, int lastDay);

    /** The date of the user's earliest expense, or null. */
    @Query("select min(t.date) from Transaction t where t.userId = :userId")
    LocalDate firstDate(Long userId);

    record DayTotal(LocalDate date, BigDecimal total) {
    }

    Optional<Transaction> findByIdAndUserId(Long id, Long userId);

    @Override
    @EntityGraph(attributePaths = {"category", "card"})
    Page<Transaction> findAll(Specification<Transaction> filter, Pageable pageable);

    @EntityGraph(attributePaths = {"category", "card"})
    List<Transaction> findTop4ByUserIdAndDateBetweenOrderByDateDescIdDesc(Long userId, LocalDate from, LocalDate to);

    @Query("""
            select new com.fishbowl.spending.transaction.TransactionRepository$CategoryTotal(
                c.id, c.name, sum(t.amount), count(t))
            from Transaction t join t.category c
            where t.userId = :userId and t.date between :from and :to
            group by c.id, c.name
            order by sum(t.amount) desc, c.name
            """)
    List<CategoryTotal> totalsByCategory(Long userId, LocalDate from, LocalDate to);

    @Query("""
            select new com.fishbowl.spending.transaction.TransactionRepository$DayTotal(t.date, sum(t.amount))
            from Transaction t
            where t.userId = :userId and t.date between :from and :to
            group by t.date
            """)
    List<DayTotal> totalsByDay(Long userId, LocalDate from, LocalDate to);
}
