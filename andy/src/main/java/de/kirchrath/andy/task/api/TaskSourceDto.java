package de.kirchrath.andy.task.api;

import io.swagger.v3.oas.annotations.media.Schema;

/** MANUAL for a manual input; otherwise the kind of the source (from step 4 on). */
@Schema(enumAsRef = true)
public enum TaskSourceDto {
    MANUAL,
    MAIL,
    CALENDAR,
    CONTRACT,
    INVOICE
}
