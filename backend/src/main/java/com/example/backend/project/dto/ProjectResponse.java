package com.example.backend.project.dto;

import com.example.backend.project.domain.Project;

/** taskCount = nombre de tâches non archivées rattachées au projet. */
public record ProjectResponse(Long id, String name, String description, long taskCount) {

    public static ProjectResponse from(Project p, long taskCount) {
        return new ProjectResponse(p.getId(), p.getName(), p.getDescription(), taskCount);
    }
}