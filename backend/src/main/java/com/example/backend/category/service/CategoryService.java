package com.example.backend.category.service;

import com.example.backend.category.domain.Category;
import com.example.backend.category.dto.CategoryRequest;
import com.example.backend.category.dto.CategoryResponse;
import com.example.backend.category.repository.CategoryRepository;
import com.example.backend.task.repository.TaskRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CategoryService {

    private final CategoryRepository repository;
    private final TaskRepository taskRepository;

    public CategoryService(CategoryRepository repository, TaskRepository taskRepository) {
        this.repository = repository;
        this.taskRepository = taskRepository;
    }

    public List<CategoryResponse> list() {
        return repository.findAllByOrderByNameAsc().stream()
                .map(this::toResponse)
                .toList();
    }

    public CategoryResponse create(CategoryRequest request) {
        String name = request.name().trim();
        if (repository.existsByNameIgnoreCase(name)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Une catégorie porte déjà ce nom");
        }
        Category category = new Category();
        category.setName(name);
        category.setColor(request.color());
        return toResponse(repository.save(category));
    }

    public CategoryResponse update(Long id, CategoryRequest request) {
        Category category = find(id);
        String name = request.name().trim();
        if (repository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Une catégorie porte déjà ce nom");
        }
        category.setName(name);
        category.setColor(request.color());
        return toResponse(repository.save(category));
    }

    /** Supprime la catégorie : elle est retirée des tâches, qui restent. */
    @Transactional
    public void delete(Long id) {
        Category category = find(id);
        repository.detachFromTasks(category.getId());
        repository.delete(category);
    }

    private Category find(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Catégorie introuvable"));
    }

    private CategoryResponse toResponse(Category category) {
        return CategoryResponse.from(category, taskRepository.countActiveByCategory(category.getId()));
    }
}