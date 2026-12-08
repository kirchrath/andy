package de.kirchrath.andy.target.converter;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.target.data.entity.Target;
import de.kirchrath.andy.target.data.entity.TargetType;
import de.kirchrath.andy.target.dto.TargetCreateDto;
import de.kirchrath.andy.target.dto.TargetDto;
import de.kirchrath.andy.target.dto.TargetUpdateDto;

@Component
public class TargetConverter {

    private final TargetMapper mapper;

    public TargetConverter(TargetMapper mapper) {
        this.mapper = mapper;
    }

    /** The password is set separately, encrypted. */
    public Target fromCreate(TargetCreateDto create, String owner) {
        return Target.builder()
                .owner(owner)
                .type(create.type() == null ? TargetType.CALDAV : mapper.toEntity(create.type()))
                .kind(mapper.toEntity(create.kind()))
                .name(create.name().strip())
                .url(strip(create.url()))
                .username(strip(create.username()))
                .build();
    }

    public Target applyUpdate(Target target, TargetUpdateDto update) {
        return target.toBuilder()
                .name(update.name().strip())
                .url(strip(update.url()))
                .username(strip(update.username()))
                .paused(update.paused())
                .build();
    }

    /** Missing or blank is missing. */
    private static String strip(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }

    public TargetDto toDto(Target target) {
        return mapper.toDto(target);
    }
}
