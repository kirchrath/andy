package de.kirchrath.andy.target.converter;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.target.data.entity.Target;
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
                .kind(mapper.toEntity(create.kind()))
                .name(create.name().strip())
                .url(create.url().strip())
                .username(create.username().strip())
                .build();
    }

    public Target applyUpdate(Target target, TargetUpdateDto update) {
        return target.toBuilder()
                .name(update.name().strip())
                .url(update.url().strip())
                .username(update.username().strip())
                .paused(update.paused())
                .build();
    }

    public TargetDto toDto(Target target) {
        return mapper.toDto(target);
    }
}
