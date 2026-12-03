package com.example.backend.member.service;

import com.example.backend.auth.service.CurrentUser;
import com.example.backend.comment.repository.TaskCommentRepository;
import com.example.backend.member.dto.MemberActiveRequest;
import com.example.backend.member.dto.MemberRequest;
import com.example.backend.member.dto.MemberResponse;
import com.example.backend.task.repository.TaskRepository;
import com.example.backend.user.domain.Role;
import com.example.backend.user.domain.User;
import com.example.backend.user.repository.UserRepository;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * US9 : gestion des membres. Lecture pour tous ; ajout, modification, activation et retrait
 * réservés au chef de projet (403). On ne peut pas agir sur son propre compte (400).
 */
@Service
public class MemberService {

    private final UserRepository users;
    private final TaskRepository taskRepository;
    private final TaskCommentRepository commentRepository;
    private final CurrentUser currentUser;

    public MemberService(UserRepository users, TaskRepository taskRepository,
            TaskCommentRepository commentRepository, CurrentUser currentUser) {
        this.users = users;
        this.taskRepository = taskRepository;
        this.commentRepository = commentRepository;
        this.currentUser = currentUser;
    }

    public List<MemberResponse> list() {
        return users.findAllByOrderByNameAsc().stream().map(MemberResponse::from).toList();
    }

    /** Le nouveau membre n'a pas de mot de passe : il le choisit avec « Mot de passe oublié ». */
    public MemberResponse create(MemberRequest request) {
        requireManager();
        String email = normalize(request.email());
        if (users.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cet email est déjà utilisé");
        }
        User user = new User();
        user.setName(request.name().trim());
        user.setEmail(email);
        user.setRole(request.role() == null ? Role.MEMBRE : request.role());
        user.setActive(true);
        return MemberResponse.from(users.save(user));
    }

    public MemberResponse update(Long id, MemberRequest request) {
        requireManager();
        User user = find(id);
        Role role = request.role() == null ? user.getRole() : request.role();
        if (currentUser.isSelf(user) && role != user.getRole()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vous ne pouvez pas changer votre propre rôle");
        }
        String email = normalize(request.email());
        boolean taken = users.findByEmailIgnoreCase(email).map(other -> !other.getId().equals(id)).orElse(false);
        if (taken) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cet email est déjà utilisé");
        }
        user.setName(request.name().trim());
        user.setEmail(email);
        user.setRole(role);
        return MemberResponse.from(users.save(user));
    }

    public MemberResponse setActive(Long id, MemberActiveRequest request) {
        requireManager();
        User user = find(id);
        if (currentUser.isSelf(user)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vous ne pouvez pas désactiver votre propre compte");
        }
        user.setActive(request.active());
        return MemberResponse.from(users.save(user));
    }

    /** Les tâches et commentaires du membre retiré restent (sans responsable, sans lien vers son compte). */
    @Transactional
    public void delete(Long id) {
        requireManager();
        User user = find(id);
        if (currentUser.isSelf(user)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vous ne pouvez pas vous retirer vous-même");
        }
        taskRepository.unassignUser(user.getId());
        taskRepository.clearCreator(user.getId());
        commentRepository.detachAuthor(user.getId());
        users.delete(user);
    }

    private void requireManager() {
        if (!currentUser.isProjectManager()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Réservé au chef de projet");
        }
    }

    private User find(Long id) {
        return users.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Membre introuvable"));
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
