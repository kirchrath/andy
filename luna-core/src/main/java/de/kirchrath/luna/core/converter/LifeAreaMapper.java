package de.kirchrath.luna.core.converter;

import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;

import de.kirchrath.luna.core.data.entity.LifeArea;
import de.kirchrath.luna.core.dto.LifeAreaDto;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface LifeAreaMapper {

    LifeArea toEntity(LifeAreaDto area);

    LifeArea toEntity(de.kirchrath.luna.core.dto.mail.LifeAreaDto area);

    LifeArea toEntity(de.kirchrath.luna.core.dto.project.LifeAreaDto area);

    LifeAreaDto toDto(LifeArea area);
}
