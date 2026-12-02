package de.kirchrath.andy.shopping.converter;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.shopping.data.entity.LifeArea;
import de.kirchrath.andy.shopping.data.entity.ShoppingItem;
import de.kirchrath.andy.shopping.data.entity.ShoppingItemSource;
import de.kirchrath.andy.shopping.data.entity.ShoppingItemStatus;
import de.kirchrath.andy.shopping.dto.LifeAreaDto;
import de.kirchrath.andy.shopping.dto.ShoppingItemCreateDto;
import de.kirchrath.andy.shopping.dto.ShoppingItemDto;
import de.kirchrath.andy.shopping.dto.ShoppingItemEventDto;
import de.kirchrath.andy.shopping.dto.ShoppingItemListItemDto;
import de.kirchrath.andy.shopping.dto.ShoppingItemStatusDto;
import de.kirchrath.andy.shopping.dto.ShoppingItemUpdateDto;

@Component
public class ShoppingItemConverter {

    private final ShoppingItemMapper shoppingItemMapper;

    public ShoppingItemConverter(ShoppingItemMapper shoppingItemMapper) {
        this.shoppingItemMapper = shoppingItemMapper;
    }

    /** A new, unedited and open item from an item event of andy-core. */
    public ShoppingItem fromCore(de.kirchrath.andy.shopping.dto.core.ShoppingItemEventDto event, UUID projectId) {
        return applyCore(ShoppingItem.builder()
                .source(ShoppingItemSource.CORE)
                .sourceId(event.getId())
                .area(shoppingItemMapper.toEntity(event.getArea()))
                .status(ShoppingItemStatus.OPEN)
                .edited(false)
                .build(), event, projectId);
    }

    /** The data of a newer item event of andy-core; status and audit stay. */
    public ShoppingItem applyCore(
            ShoppingItem shoppingItem, de.kirchrath.andy.shopping.dto.core.ShoppingItemEventDto event, UUID projectId) {
        var data = event.getData();
        return shoppingItem.toBuilder()
                .name(data.getName().trim())
                .quantity(data.getQuantity())
                .unit(blankToNull(data.getUnit()))
                .category(blankToNull(data.getCategory()))
                .note(blankToNull(data.getNote()))
                .projectId(projectId)
                .build();
    }

    /** A new open item entered by the user. */
    public ShoppingItem fromCreate(ShoppingItemCreateDto create) {
        return ShoppingItem.builder()
                .source(ShoppingItemSource.MANUAL)
                .area(shoppingItemMapper.toEntity(create.area()))
                .projectId(create.projectId())
                .name(create.name().trim())
                .quantity(create.quantity())
                .unit(blankToNull(create.unit()))
                .category(blankToNull(create.category()))
                .note(blankToNull(create.note()))
                .status(ShoppingItemStatus.OPEN)
                .edited(false)
                .build();
    }

    /** The data edited by the user; the item counts as edited from now on. */
    public ShoppingItem applyUpdate(ShoppingItem shoppingItem, ShoppingItemUpdateDto update) {
        return shoppingItem.toBuilder()
                .name(update.name().trim())
                .quantity(update.quantity())
                .unit(blankToNull(update.unit()))
                .category(blankToNull(update.category()))
                .note(blankToNull(update.note()))
                .projectId(update.projectId())
                .edited(true)
                .build();
    }

    public ShoppingItemDto toDto(ShoppingItem shoppingItem) {
        return shoppingItemMapper.toDto(shoppingItem);
    }

    public ShoppingItemEventDto toEventDto(ShoppingItem shoppingItem) {
        return shoppingItemMapper.toEventDto(shoppingItem);
    }

    public ShoppingItemListItemDto toListItemDto(ShoppingItem shoppingItem) {
        return shoppingItemMapper.toListItemDto(shoppingItem);
    }

    public ShoppingItemStatus toEntity(ShoppingItemStatusDto status) {
        return shoppingItemMapper.toEntity(status);
    }

    /** The given areas, or all areas without any. */
    public Set<LifeArea> toAreas(List<LifeAreaDto> areas) {
        return areas.isEmpty()
                ? Set.of(LifeArea.values())
                : areas.stream().map(shoppingItemMapper::toEntity).collect(Collectors.toUnmodifiableSet());
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }

    /** Names and units are compared without case and surrounding blanks. */
    public static String key(String text) {
        return text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
    }
}
