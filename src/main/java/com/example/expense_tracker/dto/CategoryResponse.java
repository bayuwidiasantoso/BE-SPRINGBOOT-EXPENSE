package com.example.expense_tracker.dto;

import com.example.expense_tracker.entity.TransactionType;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CategoryResponse {

    private Long id;
    private String name;
    private TransactionType type;
    private Long userId;

    public CategoryResponse() {
    }

    public CategoryResponse(Long id, String name, TransactionType type, Long userId) {
        this.id = id;
        this.name = name;
        this.type = type;
        this.userId = userId;
    }
}
