package de.kirchrath.andy.member.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(enumAsRef = true)
public enum MemberStatusDto {
    INVITED,
    ACTIVE
}
