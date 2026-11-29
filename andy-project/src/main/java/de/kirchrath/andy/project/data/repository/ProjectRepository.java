package de.kirchrath.andy.project.data.repository;

import java.util.Collection;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.PagingAndSortingRepository;

import de.kirchrath.andy.project.data.entity.LifeArea;
import de.kirchrath.andy.project.data.entity.Project;
import de.kirchrath.andy.project.data.entity.ProjectStatus;

public interface ProjectRepository extends CrudRepository<Project, UUID>, PagingAndSortingRepository<Project, UUID> {

    Page<Project> findByAreaIn(Collection<LifeArea> areas, Pageable pageable);

    Page<Project> findByStatusAndAreaIn(ProjectStatus status, Collection<LifeArea> areas, Pageable pageable);

    boolean existsByAreaAndNameKeyAndStatusNot(LifeArea area, String nameKey, ProjectStatus status);

    boolean existsByAreaAndNameKeyAndStatusNotAndIdNot(LifeArea area, String nameKey, ProjectStatus status, UUID id);
}
