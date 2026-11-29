package de.kirchrath.luna.appointment.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(enumAsRef = true)
public enum LifeAreaDto {
    PERSONAL,
    WORK
}
