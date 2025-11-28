package com.example.expense_tracker.dto;

import com.example.expense_tracker.entity.TransactionType;
// import jakarta.validation.constraints.NotNull;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class TransactionRequest {

    // @NotNull
    private BigDecimal amount;

    // @NotNull
    private TransactionType type;

    // @NotNull
    private LocalDate date;

    private String description;

    // @NotNull
    private Long categoryId;

    // @NotNull
    private Long userId;

    // getter & setter
}