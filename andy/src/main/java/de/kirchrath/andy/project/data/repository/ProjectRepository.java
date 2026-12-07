package de.kirchrath.andy.project.data.repository;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.ListCrudRepository;
import org.springframework.data.repository.PagingAndSortingRepository;

import de.kirchrath.andy.project.data.entity.Project;
import de.kirchrath.andy.project.data.entity.ProjectStatus;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Sort;

public interface ProjectRepository extends ListCrudRepository<Project, UUID>, PagingAndSortingRepository<Project, UUID> {

    Page<Project> findByStatus(ProjectStatus status, Pageable pageable);

    List<Project> findByStatusIn(Collection<ProjectStatus> statuses, Sort sort);

    boolean existsByNameKeyAndStatusNot(String nameKey, ProjectStatus status);

    boolean existsByNameKeyAndStatusNotAndIdNot(String nameKey, ProjectStatus status, UUID id);
}
