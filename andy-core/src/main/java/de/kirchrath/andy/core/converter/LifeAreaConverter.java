package de.kirchrath.andy.core.converter;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.core.data.entity.LifeArea;
import de.kirchrath.andy.core.dto.LifeAreaDto;

@Component
public class LifeAreaConverter {

    private final LifeAreaMapper lifeAreaMapper;

    public LifeAreaConverter(LifeAreaMapper lifeAreaMapper) {
        this.lifeAreaMapper = lifeAreaMapper;
    }

    public LifeArea toEntity(LifeAreaDto area) {
        return lifeAreaMapper.toEntity(area);
    }

    /** The given areas, or all areas without any. */
    public Set<LifeArea> toAreas(List<LifeAreaDto> areas) {
        return areas.isEmpty()
                ? Set.of(LifeArea.values())
                : areas.stream().map(lifeAreaMapper::toEntity).collect(Collectors.toUnmodifiableSet());
    }

    public LifeAreaDto toDto(LifeArea area) {
        return lifeAreaMapper.toDto(area);
    }

    public LifeArea toEntity(de.kirchrath.andy.core.dto.mail.LifeAreaDto area) {
        return lifeAreaMapper.toEntity(area);
    }

    public LifeArea toEntity(de.kirchrath.andy.core.dto.project.LifeAreaDto area) {
        return lifeAreaMapper.toEntity(area);
    }
}
