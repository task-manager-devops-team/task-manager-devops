package com.example.backend.task.service;

import com.example.backend.auth.service.CurrentUser;
import com.example.backend.category.domain.Category;
import com.example.backend.category.repository.CategoryRepository;
import com.example.backend.history.domain.HistoryAction;
import com.example.backend.history.service.HistoryService;
import com.example.backend.history.service.TaskSnapshot;
import com.example.backend.project.domain.Project;
import com.example.backend.project.repository.ProjectRepository;
import com.example.backend.task.domain.Task;
import com.example.backend.task.dto.TaskFilter;
import com.example.backend.task.dto.TaskPatchRequest;
import com.example.backend.task.dto.TaskRequest;
import com.example.backend.task.dto.TaskResponse;
import com.example.backend.task.repository.TaskRepository;
import com.example.backend.task.repository.TaskSpecifications;
import com.example.backend.user.domain.User;
import com.example.backend.user.repository.UserRepository;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class TaskService {

    private final TaskRepository repository;
    private final UserRepository userRepository;
    private final ProjectRepository projectRepository;
    private final CategoryRepository categoryRepository;
    private final CurrentUser currentUser;
    private final HistoryService history;

    public TaskService(TaskRepository repository, UserRepository userRepository,
            ProjectRepository projectRepository, CategoryRepository categoryRepository,
            CurrentUser currentUser, HistoryService history) {
        this.repository = repository;
        this.userRepository = userRepository;
        this.projectRepository = projectRepository;
        this.categoryRepository = categoryRepository;
        this.currentUser = currentUser;
        this.history = history;
    }

    /** Le chef de projet voit toutes les tâches ; un membre ne voit que celles qui lui sont assignées. */
    public List<TaskResponse> list(TaskFilter filter) {
        validate(filter);
        Long onlyAssignee = null;
        if (!currentUser.isProjectManager()) {
            Optional<User> me = currentUser.get();
            if (me.isEmpty()) return List.of();
            onlyAssignee = me.get().getId();
        }
        return repository.findAll(TaskSpecifications.matching(filter, onlyAssignee))
                .stream()
                .map(TaskResponse::from)
                .toList();
    }

    public TaskResponse get(Long id) {
        return TaskResponse.from(find(id));
    }

    @Transactional
    public TaskResponse create(TaskRequest request) {
        if (request.assigneeId() != null) requireManagerToAssign();
        Task task = apply(new Task(), request);
        User me = currentUser.get().orElse(null);
        task.setCreatedBy(me);
        // Un membre crée ses propres tâches : elles lui sont assignées (il les retrouve dans sa liste).
        if (me != null && !currentUser.isProjectManager()) task.setAssignee(me);
        task = repository.save(task);
        history.record(task, HistoryAction.CREATED);
        return TaskResponse.from(task);
    }

    /**
     * PUT : un membre peut modifier une tâche, mais pas son responsable (US8).
     * S'il n'envoie pas de responsable, le responsable actuel est conservé.
     */
    @Transactional
    public TaskResponse update(Long id, TaskRequest request) {
        Task task = find(id);
        TaskSnapshot before = TaskSnapshot.of(task);
        User previousAssignee = task.getAssignee();
        boolean manager = currentUser.isProjectManager();
        if (!manager && request.assigneeId() != null && !request.assigneeId().equals(before.assigneeId())) {
            requireManagerToAssign();
        }
        apply(task, request);
        if (!manager) task.setAssignee(previousAssignee);
        Task saved = repository.save(task);
        history.recordChanges(before, saved);
        return TaskResponse.from(saved);
    }

    @Transactional
    public TaskResponse patch(Long id, TaskPatchRequest request) {
        Task task = find(id);
        TaskSnapshot before = TaskSnapshot.of(task);
        if (request.assigneeIdProvided() && !Objects.equals(request.assigneeId(), before.assigneeId())) {
            requireManagerToAssign();
        }
        if (request.title() != null) task.setTitle(request.title());
        if (request.description() != null) task.setDescription(request.description());
        if (request.priority() != null) task.setPriority(request.priority());
        if (request.dueDate() != null) task.setDueDate(request.dueDate());
        if (request.status() != null) task.setStatus(request.status());
        if (request.archived() != null) task.setArchived(request.archived());
        if (request.categoryIdsProvided()) {
            task.setCategories(resolveCategories(request.categoryIds()));
        }
        if (request.projectIdProvided()) {
            task.setProject(resolveProject(request.projectId()));
        }
        if (request.assigneeIdProvided()) {
            task.setAssignee(resolveAssignee(request.assigneeId()));
        }
        Task saved = repository.save(task);
        history.recordChanges(before, saved);
        return TaskResponse.from(saved);
    }

    /** US17 : un membre ne supprime que ses tâches (créées par lui ou qui lui sont assignées). */
    @Transactional
    public void delete(Long id) {
        Task task = find(id);
        if (!currentUser.isProjectManager() && !isOwnTask(task)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Vous ne pouvez supprimer que vos propres tâches");
        }
        history.record(task, HistoryAction.DELETED);
        repository.delete(task);
    }

    private Task find(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tâche introuvable"));
    }

    private boolean isOwnTask(Task task) {
        return currentUser.get()
                .map(me -> sameUser(task.getCreatedBy(), me) || sameUser(task.getAssignee(), me))
                .orElse(false);
    }

    private static boolean sameUser(User user, User me) {
        return user != null && user.getId().equals(me.getId());
    }

    /** US8 : seul le chef de projet peut choisir ou changer le responsable d'une tâche. */
    private void requireManagerToAssign() {
        if (!currentUser.isProjectManager()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Seul le chef de projet peut assigner une tâche");
        }
    }

    private Task apply(Task task, TaskRequest request) {
        task.setTitle(request.title());
        task.setDescription(request.description());
        task.setDueDate(request.dueDate());
        if (request.priority() != null) task.setPriority(request.priority());
        if (request.status() != null) task.setStatus(request.status());
        if (request.archived() != null) task.setArchived(request.archived());
        task.setAssignee(resolveAssignee(request.assigneeId()));
        task.setProject(resolveProject(request.projectId()));
        if (request.categoryIds() != null) task.setCategories(resolveCategories(request.categoryIds()));
        return task;
    }

    /** US14 : 400 si une catégorie n'existe pas ; une liste nulle ou vide retire toutes les catégories. */
    private Set<Category> resolveCategories(List<Long> ids) {
        if (ids == null || ids.isEmpty()) return new LinkedHashSet<>();
        Set<Long> unique = new LinkedHashSet<>(ids);
        if (unique.contains(null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Catégorie introuvable");
        }
        List<Category> found = categoryRepository.findAllById(unique);
        if (found.size() != unique.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Catégorie introuvable");
        }
        return new LinkedHashSet<>(found);
    }

    private Project resolveProject(Long id) {
        if (id == null) return null;
        return projectRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Projet introuvable"));
    }

    /** Un compte désactivé ne peut pas recevoir de tâche (400). */
    private User resolveAssignee(Long id) {
        if (id == null) return null;
        return userRepository.findById(id)
                .filter(User::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Responsable introuvable"));
    }

    private void validate(TaskFilter filter) {
        if (filter.sort() != null
                && !filter.sort().equals("dueDate")
                && !filter.sort().equals("priority")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        if (filter.order() != null
                && !filter.order().equals("asc")
                && !filter.order().equals("desc")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        if (filter.dueFrom() != null && filter.dueTo() != null
                && filter.dueFrom().isAfter(filter.dueTo())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        if ((filter.status() != null && filter.status().stream().anyMatch(Objects::isNull))
                || (filter.priority() != null && filter.priority().stream().anyMatch(Objects::isNull))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
    }
}
