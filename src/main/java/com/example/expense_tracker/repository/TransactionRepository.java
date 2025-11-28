package com.example.expense_tracker.repository;

import com.example.expense_tracker.entity.Transaction;
import com.example.expense_tracker.entity.User;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface TransactionRepository extends JpaRepository<Transaction, Long> {
    List<Transaction> findByUserAndDateBetween(User user, LocalDate start, LocalDate end);

    Page<Transaction> findByUserId(Long userId, Pageable pageable);

    Page<Transaction> findByUserIdAndDateBetween(
            Long userId,
            LocalDate from,
            LocalDate to,
            Pageable pageable
    );
}
