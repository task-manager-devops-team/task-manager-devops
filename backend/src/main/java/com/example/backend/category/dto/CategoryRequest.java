package com.example.backend.category.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CategoryRequest(
        @NotBlank @Size(max = 40) String name,
        @NotNull @Pattern(regexp = "^#[0-9a-fA-F]{6}$", message = "must be #RRGGBB") String color) {
}