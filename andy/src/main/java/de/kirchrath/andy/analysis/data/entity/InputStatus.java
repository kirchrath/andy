package de.kirchrath.andy.analysis.data.entity;

/** RECEIVED: waits for the analysis. QUEUED: a job was given out. ANALYZED: done. FAILED: gave up, may be retried. */
public enum InputStatus {
    RECEIVED,
    QUEUED,
    ANALYZED,
    FAILED
}
