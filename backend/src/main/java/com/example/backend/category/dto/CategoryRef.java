package com.example.backend.category.dto;

import com.example.backend.category.domain.Category;

/** Catégorie telle qu'elle apparaît sur une tâche. */
public record CategoryRef(Long id, String name, String color) {

    public static CategoryRef from(Category c) {
        return new CategoryRef(c.getId(), c.getName(), c.getColor());
    }
}