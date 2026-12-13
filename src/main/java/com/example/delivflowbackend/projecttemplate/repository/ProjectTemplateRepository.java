package com.example.delivflowbackend.projecttemplate.repository;

import com.example.delivflowbackend.projecttemplate.entity.ProjectTemplate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProjectTemplateRepository extends JpaRepository<ProjectTemplate, UUID> {
    List<ProjectTemplate> findByWorkspaceIdAndDeletedAtIsNullOrderByCreatedAtDesc(
            UUID workspaceId);

    Optional<ProjectTemplate> findByIdAndWorkspaceIdAndDeletedAtIsNull(
            UUID id, UUID workspaceId);
}
