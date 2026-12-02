package de.kirchrath.andy.shopping.services;

import java.math.BigDecimal;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.shopping.converter.ShoppingItemConverter;
import de.kirchrath.andy.shopping.data.entity.CoreShoppingItemProjection;
import de.kirchrath.andy.shopping.data.entity.ProjectStatus;
import de.kirchrath.andy.shopping.data.entity.ShoppingItem;
import de.kirchrath.andy.shopping.data.entity.ShoppingItemSource;
import de.kirchrath.andy.shopping.data.entity.ShoppingItemStatus;
import de.kirchrath.andy.shopping.data.repository.CoreShoppingItemProjectionRepository;
import de.kirchrath.andy.shopping.data.repository.ProjectProjectionRepository;
import de.kirchrath.andy.shopping.data.repository.ShoppingItemRepository;
import de.kirchrath.andy.shopping.dto.core.ShoppingItemEventDto;

import lombok.extern.slf4j.Slf4j;

/**
 * Processes item events of andy-core: only newer versions pass the projection. An item that is on the list already
 * (open, same name and unit, same area) is not added again; its quantity grows instead.
 */
@Slf4j
@Service
@Transactional
public class CoreShoppingItemDomainService {

    private final CoreShoppingItemProjectionRepository projectionRepository;
    private final ProjectProjectionRepository projectProjectionRepository;
    private final ShoppingItemRepository shoppingItemRepository;
    private final JdbcAggregateTemplate aggregateTemplate;
    private final ShoppingItemConverter shoppingItemConverter;
    private final ApplicationEventPublisher eventPublisher;

    public CoreShoppingItemDomainService(
            CoreShoppingItemProjectionRepository projectionRepository,
            ProjectProjectionRepository projectProjectionRepository,
            ShoppingItemRepository shoppingItemRepository,
            JdbcAggregateTemplate aggregateTemplate,
            ShoppingItemConverter shoppingItemConverter,
            ApplicationEventPublisher eventPublisher) {
        this.projectionRepository = projectionRepository;
        this.projectProjectionRepository = projectProjectionRepository;
        this.shoppingItemRepository = shoppingItemRepository;
        this.aggregateTemplate = aggregateTemplate;
        this.shoppingItemConverter = shoppingItemConverter;
        this.eventPublisher = eventPublisher;
    }

    public void process(ShoppingItemEventDto event) {
        var coreVersion = event.getAudit().getVersion();
        var projection = projectionRepository.findByCoreShoppingItemId(event.getId());
        if (projection.isEmpty()) {
            // The projection has no optimistic lock, so Spring Data cannot tell a new one from an existing one.
            aggregateTemplate.insert(new CoreShoppingItemProjection(null, event.getId(), coreVersion));
            addOrMerge(event);
            return;
        }
        if (projection.get().version() >= coreVersion) {
            log.debug("Ignored core item {} in version {}; version {} was processed already",
                    event.getId(), coreVersion, projection.get().version());
            return;
        }
        projectionRepository.save(projection.get().withVersion(coreVersion));
        var item = shoppingItemRepository.findBySourceAndSourceId(ShoppingItemSource.CORE, event.getId());
        if (item.isEmpty() || item.get().edited()) {
            log.debug("Kept core item {} version {}: it was merged into another item or edited", event.getId(), coreVersion);
            return;
        }
        publish(shoppingItemRepository.save(shoppingItemConverter.applyCore(item.get(), event, usableProject(event))));
    }

    private void addOrMerge(ShoppingItemEventDto event) {
        var created = shoppingItemConverter.fromCore(event, usableProject(event));
        var twin = shoppingItemRepository.findByAreaAndStatus(created.area(), ShoppingItemStatus.OPEN).stream()
                .filter(open -> sameArticle(open, created))
                .findFirst();
        if (twin.isEmpty()) {
            publish(shoppingItemRepository.save(created));
            return;
        }
        log.debug("Merged core item {} into item {}", event.getId(), twin.get().id());
        publish(shoppingItemRepository.save(
                twin.get().toBuilder().quantity(sum(twin.get().quantity(), created.quantity())).build()));
    }

    private static boolean sameArticle(ShoppingItem open, ShoppingItem other) {
        return ShoppingItemConverter.key(open.name()).equals(ShoppingItemConverter.key(other.name()))
                && ShoppingItemConverter.key(open.unit()).equals(ShoppingItemConverter.key(other.unit()));
    }

    /** Without a quantity the item is there once; a quantity is added to another one, and a missing one counts as nothing. */
    private static BigDecimal sum(BigDecimal existing, BigDecimal added) {
        if (added == null) {
            return existing;
        }
        return existing == null ? added : existing.add(added);
    }

    /** A project that was rejected already (its event can overtake the one of the item) is not assigned. */
    private UUID usableProject(ShoppingItemEventDto event) {
        var projectId = event.getProjectId();
        if (projectId == null) {
            return null;
        }
        return projectProjectionRepository.findByProjectId(projectId)
                .filter(project -> project.status() == ProjectStatus.REJECTED)
                .isPresent() ? null : projectId;
    }

    private void publish(ShoppingItem item) {
        eventPublisher.publishEvent(new ShoppingItemChangedEvent(shoppingItemConverter.toEventDto(item)));
    }
}
