package de.kirchrath.andy.shopping.services;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.shopping.converter.ShoppingItemConverter;
import de.kirchrath.andy.shopping.data.entity.ProjectStatus;
import de.kirchrath.andy.shopping.data.entity.ShoppingItem;
import de.kirchrath.andy.shopping.data.entity.ShoppingItemStatus;
import de.kirchrath.andy.shopping.data.repository.ProjectProjectionRepository;
import de.kirchrath.andy.shopping.data.repository.ShoppingItemRepository;
import de.kirchrath.andy.shopping.dto.LifeAreaDto;
import de.kirchrath.andy.shopping.dto.ShoppingItemCreateDto;
import de.kirchrath.andy.shopping.dto.ShoppingItemDto;
import de.kirchrath.andy.shopping.dto.ShoppingItemListDto;
import de.kirchrath.andy.shopping.dto.ShoppingItemRemovedDto;
import de.kirchrath.andy.shopping.dto.ShoppingItemStatusDto;
import de.kirchrath.andy.shopping.dto.ShoppingItemUpdateDto;
import de.kirchrath.andy.shopping.exception.ProjectNotAllowedException;
import de.kirchrath.andy.shopping.exception.ShoppingItemNotFoundException;
import de.kirchrath.andy.shopping.exception.ShoppingItemVersionConflictException;

@Service
@Transactional
public class ShoppingItemDomainService {

    /** By category (without category last), then by name, then in the order the items arrived. */
    private static final Comparator<ShoppingItem> LIST_ORDER = Comparator
            .comparing((ShoppingItem item) -> item.category() == null ? 1 : 0)
            .thenComparing(item -> ShoppingItemConverter.key(item.category()))
            .thenComparing(item -> ShoppingItemConverter.key(item.name()))
            .thenComparing(ShoppingItem::createdDate);

    private final ShoppingItemRepository shoppingItemRepository;
    private final ProjectProjectionRepository projectProjectionRepository;
    private final ShoppingItemConverter shoppingItemConverter;
    private final TimeProvider timeProvider;
    private final ApplicationEventPublisher eventPublisher;

    public ShoppingItemDomainService(
            ShoppingItemRepository shoppingItemRepository,
            ProjectProjectionRepository projectProjectionRepository,
            ShoppingItemConverter shoppingItemConverter,
            TimeProvider timeProvider,
            ApplicationEventPublisher eventPublisher) {
        this.shoppingItemRepository = shoppingItemRepository;
        this.projectProjectionRepository = projectProjectionRepository;
        this.shoppingItemConverter = shoppingItemConverter;
        this.timeProvider = timeProvider;
        this.eventPublisher = eventPublisher;
    }

    /** The items of the areas (all but the removed ones if no status is given), by category and name. */
    @Transactional(readOnly = true)
    public ShoppingItemListDto listShoppingItems(ShoppingItemStatusDto status, List<LifeAreaDto> areas, UUID project) {
        var lifeAreas = shoppingItemConverter.toAreas(areas);
        var found = status == null
                ? shoppingItemRepository.findByAreaInAndStatusNot(lifeAreas, ShoppingItemStatus.REMOVED)
                : shoppingItemRepository.findByAreaInAndStatus(lifeAreas, shoppingItemConverter.toEntity(status));
        var items = found.stream()
                .filter(item -> project == null || project.equals(item.projectId()))
                .sorted(LIST_ORDER)
                .map(shoppingItemConverter::toListItemDto)
                .toList();
        return new ShoppingItemListDto(items, items.size());
    }

    /** The categories of the items of the given areas, sorted, as suggestions for the category of an item. */
    @Transactional(readOnly = true)
    public List<String> listCategories(List<LifeAreaDto> areas) {
        return shoppingItemRepository
                .findByAreaInAndStatusNot(shoppingItemConverter.toAreas(areas), ShoppingItemStatus.REMOVED)
                .stream()
                .map(ShoppingItem::category)
                .filter(Objects::nonNull)
                .distinct()
                .sorted(Comparator.comparing(ShoppingItemConverter::key))
                .toList();
    }

    @Transactional(readOnly = true)
    public ShoppingItemDto getShoppingItem(UUID id) {
        return shoppingItemConverter.toDto(findItem(id));
    }

    public ShoppingItemDto createShoppingItem(ShoppingItemCreateDto create) {
        var item = shoppingItemConverter.fromCreate(create);
        // The item has the project already, so it is checked as if it had none.
        checkProject(item.toBuilder().projectId(null).build(), create.projectId());
        return save(item);
    }

    public ShoppingItemDto updateShoppingItem(UUID id, ShoppingItemUpdateDto update) {
        var item = findItem(id);
        if (!item.version().equals(update.version())) {
            throw new ShoppingItemVersionConflictException(id, update.version(), item.version());
        }
        checkProject(item, update.projectId());
        return save(shoppingItemConverter.applyUpdate(item, update));
    }

    public ShoppingItemDto buyShoppingItem(UUID id) {
        var item = findItem(id);
        if (item.status() == ShoppingItemStatus.BOUGHT) {
            return shoppingItemConverter.toDto(item);
        }
        return save(item.toBuilder().status(ShoppingItemStatus.BOUGHT).boughtDate(timeProvider.now()).build());
    }

    /** Puts a bought (or removed) item on the list again. */
    public ShoppingItemDto reopenShoppingItem(UUID id) {
        var item = findItem(id);
        if (item.status() == ShoppingItemStatus.OPEN) {
            return shoppingItemConverter.toDto(item);
        }
        return save(item.toBuilder().status(ShoppingItemStatus.OPEN).boughtDate(null).build());
    }

    public ShoppingItemDto removeShoppingItem(UUID id) {
        var item = findItem(id);
        if (item.status() == ShoppingItemStatus.REMOVED) {
            return shoppingItemConverter.toDto(item);
        }
        return save(item.toBuilder().status(ShoppingItemStatus.REMOVED).build());
    }

    /** Removes all bought items of the areas from the list (they stay as removed ones for the other services). */
    public ShoppingItemRemovedDto removeBoughtShoppingItems(List<LifeAreaDto> areas) {
        var bought = shoppingItemRepository.findByAreaInAndStatus(
                shoppingItemConverter.toAreas(areas), ShoppingItemStatus.BOUGHT);
        bought.forEach(item -> save(item.toBuilder().status(ShoppingItemStatus.REMOVED).build()));
        return new ShoppingItemRemovedDto(bought.size());
    }

    /** A project the item has already is always fine; a new one must be active and of the area of the item. */
    private void checkProject(ShoppingItem item, UUID projectId) {
        if (projectId == null || projectId.equals(item.projectId())) {
            return;
        }
        projectProjectionRepository.findByProjectId(projectId)
                .filter(project -> project.area() == item.area() && project.status() == ProjectStatus.ACTIVE)
                .orElseThrow(() -> new ProjectNotAllowedException(projectId));
    }

    private ShoppingItem findItem(UUID id) {
        return shoppingItemRepository.findById(id).orElseThrow(() -> new ShoppingItemNotFoundException(id));
    }

    private ShoppingItemDto save(ShoppingItem item) {
        var saved = shoppingItemRepository.save(item);
        eventPublisher.publishEvent(new ShoppingItemChangedEvent(shoppingItemConverter.toEventDto(saved)));
        return shoppingItemConverter.toDto(saved);
    }
}
