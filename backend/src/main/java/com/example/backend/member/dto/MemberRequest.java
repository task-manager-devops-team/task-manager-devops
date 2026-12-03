package com.example.backend.member.dto;

import com.example.backend.user.domain.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Ajout ou modification d'un membre ; rôle MEMBRE par défaut. */
public record MemberRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Email @Size(max = 255) String email,
        Role role) {
}
