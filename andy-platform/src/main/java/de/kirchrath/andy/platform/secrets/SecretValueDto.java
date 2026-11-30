package de.kirchrath.andy.platform.secrets;

import jakarta.validation.constraints.NotBlank;

public record SecretValueDto(@NotBlank String value) {
}
