package de.kirchrath.andy.oauthapp.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

public record OAuthApplicationListDto(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<OAuthApplicationDto> items) {
}
