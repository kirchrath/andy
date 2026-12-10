package de.kirchrath.andy.member.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

public record MemberListDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<MemberListItemDto> items,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int totalPages,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long totalCount) {
}
