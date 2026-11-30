package de.kirchrath.andy.platform.secrets;

import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

/**
 * Lets the shell (and a developer without shell) hand secrets to a service of the local edition. Values are only written, never
 * read: {@code GET} lists the names. The calls need the token of the local edition like every other call.
 */
@RestController
public class SecretController {

    /** Names are short and plain, so they cannot be used for anything else. */
    static final String NAME_PATTERN = "[A-Za-z0-9._-]{1,100}";

    private final SecretStore store;

    public SecretController(SecretStore store) {
        this.store = store;
    }

    @GetMapping("/settings/secrets")
    public Set<String> names() {
        return store.names();
    }

    @PutMapping("/settings/secrets/{name}")
    public ResponseEntity<Void> put(@PathVariable String name, @Valid @RequestBody SecretValueDto secret) {
        if (!name.matches(NAME_PATTERN)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        store.put(name, secret.value());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/settings/secrets/{name}")
    public ResponseEntity<Void> delete(@PathVariable String name) {
        return store.remove(name) ? ResponseEntity.noContent().build() : ResponseEntity.notFound().build();
    }
}
