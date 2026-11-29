package de.kirchrath.andy.core.converter;

import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;

import de.kirchrath.andy.core.data.entity.LifeArea;
import de.kirchrath.andy.core.dto.LifeAreaDto;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface LifeAreaMapper {

    LifeArea toEntity(LifeAreaDto area);

    LifeArea toEntity(de.kirchrath.andy.core.dto.mail.LifeAreaDto area);

    LifeArea toEntity(de.kirchrath.andy.core.dto.project.LifeAreaDto area);

    LifeAreaDto toDto(LifeArea area);
}
