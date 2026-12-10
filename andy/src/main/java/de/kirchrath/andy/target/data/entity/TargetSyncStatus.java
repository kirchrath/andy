package de.kirchrath.andy.target.data.entity;

/** PENDING: to be sent; DONE: the target has the latest state; FAILED: the last try failed, another follows; GONE: deleted in the target, not sent again. */
public enum TargetSyncStatus {
    PENDING,
    DONE,
    FAILED,
    GONE
}
