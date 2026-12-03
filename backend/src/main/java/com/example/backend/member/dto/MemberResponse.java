package com.example.backend.member.dto;

import com.example.backend.user.domain.Role;
import com.example.backend.user.domain.User;

public record MemberResponse(Long id, String name, String email, Role role, boolean active) {

    public static MemberResponse from(User u) {
        return new MemberResponse(u.getId(), u.getName(), u.getEmail(), u.getRole(), u.isActive());
    }
}
