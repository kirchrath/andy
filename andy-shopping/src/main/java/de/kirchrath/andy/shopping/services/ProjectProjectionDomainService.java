package de.kirchrath.andy.shopping.services;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.shopping.converter.ShoppingItemConverter;
import de.kirchrath.andy.shopping.converter.ProjectProjectionConverter;
import de.kirchrath.andy.shopping.data.entity.ProjectStatus;
import de.kirchrath.andy.shopping.data.repository.ShoppingItemRepository;
import de.kirchrath.andy.shopping.data.repository.ProjectProjectionRepository;
import de.kirchrath.andy.shopping.dto.project.ProjectEventDto;
import lombok.extern.slf4j.Slf4j;

/**
 * Keeps the copy of the projects of andy-project. A rejected project is taken from the items that had it; an
 * archived one stays, so that finished work keeps its project.
 */
@Slf4j
@Service
@Transactional
public class ProjectProjectionDomainService {

    private final ProjectProjectionRepository projectProjectionRepository;
    private final ShoppingItemRepository shoppingItemRepository;
    private final JdbcAggregateTemplate aggregateTemplate;
    private final ProjectProjectionConverter projectProjectionConverter;
    private final ShoppingItemConverter shoppingItemConverter;
    private final ApplicationEventPublisher eventPublisher;

    public ProjectProjectionDomainService(
            ProjectProjectionRepository projectProjectionRepository,
            ShoppingItemRepository shoppingItemRepository,
            JdbcAggregateTemplate aggregateTemplate,
            ProjectProjectionConverter projectProjectionConverter,
            ShoppingItemConverter shoppingItemConverter,
            ApplicationEventPublisher eventPublisher) {
        this.projectProjectionRepository = projectProjectionRepository;
        this.shoppingItemRepository = shoppingItemRepository;
        this.aggregateTemplate = aggregateTemplate;
        this.projectProjectionConverter = projectProjectionConverter;
        this.shoppingItemConverter = shoppingItemConverter;
        this.eventPublisher = eventPublisher;
    }

    public void process(ProjectEventDto event) {
        var projection = projectProjectionRepository.findByProjectId(event.getId());
        if (projection.isEmpty()) {
            // The projection has no optimistic lock, so Spring Data cannot tell a new one from an existing one.
            aggregateTemplate.insert(projectProjectionConverter.fromEvent(event));
        } else if (projection.get().version() < event.getAudit().getVersion()) {
            projectProjectionRepository.save(projectProjectionConverter.applyEvent(projection.get(), event));
        } else {
            log.debug("Ignored project {} in version {}; version {} was processed already",
                    event.getId(), event.getAudit().getVersion(), projection.get().version());
            return;
        }
        if (projectProjectionConverter.fromEvent(event).status() == ProjectStatus.REJECTED) {
            removeFromItems(event);
        }
    }

    private void removeFromItems(ProjectEventDto event) {
        shoppingItemRepository.findByProjectId(event.getId()).forEach(shoppingItem -> {
            var saved = shoppingItemRepository.save(shoppingItem.toBuilder().projectId(null).build());
            eventPublisher.publishEvent(new ShoppingItemChangedEvent(shoppingItemConverter.toEventDto(saved)));
        });
    }
}
