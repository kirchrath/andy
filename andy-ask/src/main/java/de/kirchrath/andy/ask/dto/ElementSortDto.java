package de.kirchrath.andy.ask.dto;

/** How a search orders its hits: most recently changed first, or by the date of the element (due date, beginning, creation). */
public enum ElementSortDto {
    CHANGED_DESC,
    DATE_ASC,
    DATE_DESC
}
