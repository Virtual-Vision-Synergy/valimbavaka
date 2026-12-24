package org.vvs.valimbavaka.feature.expense.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import org.vvs.valimbavaka.feature.expense.domain.Expense;
import org.vvs.valimbavaka.feature.expense.domain.ExpenseFilter;
import org.vvs.valimbavaka.shared.operation.OperationRepository;

/** An expense is never deleted (JNL-02): no delete method, no {@code JpaRepository}. */
public interface ExpenseRepository extends OperationRepository<Expense, UUID> {

    /** Next number of the expense sequence (gaps are possible, a number is never reused). */
    @Query(value = "select nextval('expense_number_seq')", nativeQuery = true)
    long nextNumber();

    /** Expense locked in write until the end of the transaction: two cancellations are serialized. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Expense e where e.id = :id")
    Optional<Expense> findByIdForUpdate(UUID id);

    /** Expenses of the period; the search looks into the number, the reason and the beneficiary. */
    @Query("""
            select e from Expense e
            where e.businessDate between :#{#filter.from} and :#{#filter.to}
              and (:#{#filter.category} is null or e.category = :#{#filter.category})
              and (:#{#filter.status} is null or e.status = :#{#filter.status})
              and (lower(e.number) like lower(concat('%', :search, '%'))
                or lower(e.reason) like lower(concat('%', :search, '%'))
                or lower(coalesce(e.beneficiary, '')) like lower(concat('%', :search, '%')))
            """)
    Page<Expense> search(ExpenseFilter filter, String search, Pageable pageable);

    /** Validated expenses of the period by category and payment method. */
    @Query("""
            select new org.vvs.valimbavaka.feature.expense.repository.ExpenseTotal(
                e.category, e.paymentMethod, count(e), sum(e.amount))
            from Expense e
            where e.businessDate between :from and :to
              and e.status = org.vvs.valimbavaka.feature.expense.domain.ExpenseStatus.VALIDATED
            group by e.category, e.paymentMethod
            """)
    List<ExpenseTotal> totalsBetween(LocalDate from, LocalDate to);

    /** Validated cash expenses and withdrawals of the day by location; a location without one is absent. */
    @Query("""
            select new org.vvs.valimbavaka.feature.expense.repository.CashExpenseTotal(
                e.stockLocationId,
                sum(case when e.category =
                    org.vvs.valimbavaka.feature.expense.domain.ExpenseCategory.WITHDRAWAL
                    then 0 else e.amount end),
                sum(case when e.category =
                    org.vvs.valimbavaka.feature.expense.domain.ExpenseCategory.WITHDRAWAL
                    then e.amount else 0 end))
            from Expense e
            where e.businessDate = :day
              and e.status = org.vvs.valimbavaka.feature.expense.domain.ExpenseStatus.VALIDATED
              and e.paymentMethod = org.vvs.valimbavaka.feature.expense.domain.ExpensePayment.CASH
            group by e.stockLocationId
            """)
    List<CashExpenseTotal> cashTotalsOn(LocalDate day);
}
