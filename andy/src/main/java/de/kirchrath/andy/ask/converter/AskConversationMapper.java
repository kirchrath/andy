package de.kirchrath.andy.ask.converter;

import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;

import de.kirchrath.andy.ask.data.entity.AskConversation;
import de.kirchrath.andy.ask.data.entity.AskRole;
import de.kirchrath.andy.ask.dto.AskConversationDto;
import de.kirchrath.andy.ask.dto.AskRoleDto;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface AskConversationMapper {

    AskConversationDto toDto(AskConversation conversation);

    AskRoleDto toDto(AskRole role);
}
