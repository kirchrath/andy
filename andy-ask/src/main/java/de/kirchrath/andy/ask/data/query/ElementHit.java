package de.kirchrath.andy.ask.data.query;

import de.kirchrath.andy.ask.data.entity.AskElement;

/** An element found by a search, with the name of its project. */
public record ElementHit(AskElement element, String projectName) {
}
