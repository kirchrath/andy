package de.kirchrath.andy.alert.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(enumAsRef = true)
public enum OriginSourceDto {
    MANUAL,
    MAIL,
    KAFKA
}
