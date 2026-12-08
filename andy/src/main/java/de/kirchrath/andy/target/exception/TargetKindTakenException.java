package de.kirchrath.andy.target.exception;

import de.kirchrath.andy.target.data.entity.TargetKind;

/** The member has a target for this kind already. */
public class TargetKindTakenException extends RuntimeException {

    public TargetKindTakenException(TargetKind kind) {
        super("There is a target for " + kind + " already");
    }
}
