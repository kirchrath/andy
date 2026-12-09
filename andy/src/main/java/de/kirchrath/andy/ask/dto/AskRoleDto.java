package de.kirchrath.andy.ask.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(enumAsRef = true)
public enum AskRoleDto {
    MEMBER,
    ASSISTANT
}
