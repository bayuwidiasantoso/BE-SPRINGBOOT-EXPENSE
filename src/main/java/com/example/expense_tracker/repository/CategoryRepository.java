package com.example.expense_tracker.repository;


import com.example.expense_tracker.entity.Category;
import com.example.expense_tracker.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CategoryRepository extends JpaRepository<Category, Long> {
    List<Category> findByUser(User user);

    Optional<Category> findByUserAndNameIgnoreCase(User user, String name);

    // kalau mau cari berdasarkan userId langsung, bisa juga:
    Optional<Category> findByUserIdAndNameIgnoreCase(Long userId, String name);
}