package de.kirchrath.andy.ask.converter;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.ask.data.entity.AskMessage;
import de.kirchrath.andy.ask.dto.AskItemDto;
import de.kirchrath.andy.ask.dto.AskMessageDto;
import de.kirchrath.andy.ask.dto.AskSourceDto;

@Component
public class AskMessageConverter {

    private final AskConversationMapper mapper;

    public AskMessageConverter(AskConversationMapper mapper) {
        this.mapper = mapper;
    }

    /** @param items the items that still exist, by id; sources that are gone are left out */
    public AskMessageDto toDto(AskMessage message, Map<UUID, AskItemDto> items) {
        var sources = message.sources().stream()
                .map(UUID::fromString)
                .map(items::get)
                .filter(java.util.Objects::nonNull)
                .map(item -> new AskSourceDto(item.id(), item.kind(), item.title()))
                .toList();
        return new AskMessageDto(message.id(), mapper.toDto(message.role()), message.content(), sources, message.createdDate());
    }

    public List<UUID> sourceIds(List<AskMessage> messages) {
        return messages.stream().flatMap(message -> message.sources().stream()).map(UUID::fromString).distinct().toList();
    }
}
