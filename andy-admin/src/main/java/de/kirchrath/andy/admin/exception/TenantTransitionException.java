package de.kirchrath.andy.admin.exception;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** The action is not possible in the current status of the tenant. */
@ResponseStatus(HttpStatus.CONFLICT)
public class TenantTransitionException extends RuntimeException {

    public TenantTransitionException(UUID id, String action, String status) {
        super("Tenant " + id + " cannot " + action + " in status " + status);
    }
}
