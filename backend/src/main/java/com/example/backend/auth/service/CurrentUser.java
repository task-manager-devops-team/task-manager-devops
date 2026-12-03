package com.example.backend.auth.service;

import com.example.backend.user.domain.User;
import com.example.backend.user.repository.UserRepository;
import java.util.Optional;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** Utilisateur connecté pour la requête en cours (lu dans le contexte de Spring Security). */
@Component
public class CurrentUser {

    private final UserRepository users;

    public CurrentUser(UserRepository users) {
        this.users = users;
    }

    public Optional<User> get() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getName() == null) {
            return Optional.empty();
        }
        return users.findByEmailIgnoreCase(auth.getName());
    }

    public boolean isProjectManager() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_CHEF_PROJET".equals(a.getAuthority()));
    }

    /** Nom affiché comme auteur dans l'historique. */
    public String displayName() {
        return get().map(User::getName).orElseGet(() -> {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            return auth == null || auth.getName() == null ? "Système" : auth.getName();
        });
    }

    public boolean isSelf(User user) {
        return get().map(me -> me.getId().equals(user.getId())).orElse(false);
    }
}
