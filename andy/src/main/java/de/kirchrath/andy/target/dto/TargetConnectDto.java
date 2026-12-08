package de.kirchrath.andy.target.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** The address at which the member gives the consent for a target at Google. */
public record TargetConnectDto(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String url) {
}
