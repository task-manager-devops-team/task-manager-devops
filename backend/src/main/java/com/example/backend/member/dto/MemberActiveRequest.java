package com.example.backend.member.dto;

import jakarta.validation.constraints.NotNull;

public record MemberActiveRequest(@NotNull Boolean active) {
}
