package de.kirchrath.andy.member.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Invites the person with the e-mail as member; owners appoint further owners later (TASK-37). */
public record MemberInviteDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 254) @NotBlank @Email @Size(max = 254)
        String email) {
}
