package com.example.backend.category.dto;

import com.example.backend.category.domain.Category;

/** taskCount = nombre de tâches non archivées qui portent cette catégorie. */
public record CategoryResponse(Long id, String name, String color, long taskCount) {

    public static CategoryResponse from(Category c, long taskCount) {
        return new CategoryResponse(c.getId(), c.getName(), c.getColor(), taskCount);
    }
}