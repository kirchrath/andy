package de.kirchrath.andy.shopping.converter;

import java.util.Locale;
import java.util.UUID;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.shopping.api.ShoppingItemDataDto;
import de.kirchrath.andy.shopping.api.ShoppingItemEventDto;
import de.kirchrath.andy.shopping.data.entity.ShoppingItem;
import de.kirchrath.andy.shopping.dto.ShoppingItemDto;

@Component
public class ShoppingItemConverter {

    private final ShoppingItemMapper mapper;

    public ShoppingItemConverter(ShoppingItemMapper mapper) {
        this.mapper = mapper;
    }

    public ShoppingItem toNewItem(String text, int quantity) {
        return ShoppingItem.builder().id(UUID.randomUUID()).text(text.strip()).textKey(keyOf(text)).quantity(quantity).build();
    }

    /** The text without case and with single spaces; items of the same key are the same item. */
    public static String keyOf(String text) {
        return text.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    public ShoppingItemDto toDto(ShoppingItem item) {
        return mapper.toDto(item);
    }

    public ShoppingItemEventDto toEventDto(ShoppingItem item) {
        return mapper.toEventDto(item);
    }

    /** The last event of an item that is removed from the list. */
    public ShoppingItemEventDto toDeletedEventDto(ShoppingItem item) {
        var event = mapper.toEventDto(item);
        var data = event.data();
        return new ShoppingItemEventDto(event.id(), event.audit(),
                new ShoppingItemDataDto(data.text(), data.quantity(), data.checked(), data.checkedDate(), true));
    }
}
