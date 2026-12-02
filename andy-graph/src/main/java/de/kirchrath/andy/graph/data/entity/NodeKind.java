package de.kirchrath.andy.graph.data.entity;

/** Elements and projects are the nodes of the data, tags and days connect them (hubs). */
public enum NodeKind {
    TASK,
    NOTE,
    APPOINTMENT,
    ALERT,
    INVOICE,
    CONTRACT,
    SHOPPING_ITEM,
    PROJECT,
    TAG,
    DAY;

    public boolean isHub() {
        return this == TAG || this == DAY;
    }
}
