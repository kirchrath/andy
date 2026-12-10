package de.kirchrath.andy.tenant.inbound;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import de.kirchrath.andy.tenant.exception.LastTenantException;
import de.kirchrath.andy.tenant.exception.TenantNotFoundException;

/** The status is not declared per annotation, otherwise springdoc would add it to every operation. */
@RestControllerAdvice(assignableTypes = LocalTenantController.class)
public class LocalTenantExceptionHandler {

    @ExceptionHandler(TenantNotFoundException.class)
    public ResponseEntity<Void> handleNotFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }

    @ExceptionHandler(LastTenantException.class)
    public ResponseEntity<Void> handleLastTenant() {
        return ResponseEntity.status(HttpStatus.CONFLICT).build();
    }
}
