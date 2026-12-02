package de.kirchrath.andy.core.converter;

import java.util.UUID;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.core.data.entity.ShoppingItemElement;
import de.kirchrath.andy.core.data.entity.OutboundEvent;
import de.kirchrath.andy.core.dto.ShoppingItemEventDataDto;
import de.kirchrath.andy.core.dto.ShoppingItemEventDto;

@Component
public class ShoppingItemElementConverter {

    private final ShoppingItemElementMapper shoppingItemElementMapper;

    public ShoppingItemElementConverter(ShoppingItemElementMapper shoppingItemElementMapper) {
        this.shoppingItemElementMapper = shoppingItemElementMapper;
    }

    public ShoppingItemElement toEntity(UUID outboundEventId, ShoppingItemEventDataDto data) {
        return shoppingItemElementMapper.toEntity(outboundEventId, data);
    }

    public ShoppingItemEventDto toEventDto(OutboundEvent outboundEvent, ShoppingItemElement element) {
        return shoppingItemElementMapper.toEventDto(outboundEvent, element);
    }
}
