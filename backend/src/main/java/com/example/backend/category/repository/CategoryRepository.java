package com.example.backend.category.repository;

import com.example.backend.category.domain.Category;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    List<Category> findAllByOrderByNameAsc();

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    /** US14 : retire la catégorie de toutes les tâches avant sa suppression. */
    @Modifying
    @Query(value = "delete from task_categories where category_id = :categoryId", nativeQuery = true)
    int detachFromTasks(@Param("categoryId") Long categoryId);
}