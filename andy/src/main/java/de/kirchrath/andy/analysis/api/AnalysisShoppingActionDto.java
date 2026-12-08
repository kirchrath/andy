package de.kirchrath.andy.analysis.api;

import io.swagger.v3.oas.annotations.media.Schema;

/** What an input says about a product: it has to be bought or it is done. */
@Schema(enumAsRef = true)
public enum AnalysisShoppingActionDto {
    ADD,
    CHECK
}
