package de.kirchrath.andy.project.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(enumAsRef = true)
public enum LifeAreaDto {
    PERSONAL,
    WORK
}
