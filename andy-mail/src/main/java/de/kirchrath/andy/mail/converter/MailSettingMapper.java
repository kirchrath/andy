package de.kirchrath.andy.mail.converter;

import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;

import de.kirchrath.andy.mail.data.entity.LifeArea;
import de.kirchrath.andy.mail.dto.LifeAreaDto;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface MailSettingMapper {

    LifeArea toEntity(LifeAreaDto area);

    LifeAreaDto toDto(LifeArea area);
}
