package com.example.backend.project.service;

import com.example.backend.project.domain.Project;
import com.example.backend.project.dto.ProjectRequest;
import com.example.backend.project.dto.ProjectResponse;
import com.example.backend.project.repository.ProjectRepository;
import com.example.backend.task.repository.TaskRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ProjectService {

    private final ProjectRepository repository;
    private final TaskRepository taskRepository;

    public ProjectService(ProjectRepository repository, TaskRepository taskRepository) {
        this.repository = repository;
        this.taskRepository = taskRepository;
    }

    public List<ProjectResponse> list() {
        return repository.findAllByOrderByNameAsc().stream()
                .map(this::toResponse)
                .toList();
    }

    public ProjectResponse create(ProjectRequest request) {
        String name = request.name().trim();
        if (repository.existsByNameIgnoreCase(name)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Un projet porte déjà ce nom");
        }
        Project project = new Project();
        apply(project, name, request.description());
        return toResponse(repository.save(project));
    }

    public ProjectResponse update(Long id, ProjectRequest request) {
        Project project = find(id);
        String name = request.name().trim();
        if (repository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Un projet porte déjà ce nom");
        }
        apply(project, name, request.description());
        return toResponse(repository.save(project));
    }

    /** Supprime le projet ; ses tâches restent, sans projet. */
    @Transactional
    public void delete(Long id) {
        Project project = find(id);
        taskRepository.detachProject(project.getId());
        repository.delete(project);
    }

    private void apply(Project project, String name, String description) {
        project.setName(name);
        project.setDescription(description == null || description.isBlank() ? null : description.trim());
    }

    private Project find(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Projet introuvable"));
    }

    private ProjectResponse toResponse(Project project) {
        return ProjectResponse.from(project, taskRepository.countByProject_IdAndArchivedFalse(project.getId()));
    }
}