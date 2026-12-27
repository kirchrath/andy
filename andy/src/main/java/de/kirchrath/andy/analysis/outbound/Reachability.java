package de.kirchrath.andy.analysis.outbound;

/** Whether the AI provider can be asked; an unknown address is either mistyped or the name of a computer that is off. */
public enum Reachability {
    REACHABLE,
    NOT_REACHABLE,
    ADDRESS_UNKNOWN
}
