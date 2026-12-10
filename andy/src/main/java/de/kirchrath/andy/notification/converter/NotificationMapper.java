package de.kirchrath.andy.notification.converter;

import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;

import de.kirchrath.andy.notification.data.entity.Notification;
import de.kirchrath.andy.notification.dto.NotificationDto;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface NotificationMapper {

    NotificationDto toDto(Notification notification);
}
