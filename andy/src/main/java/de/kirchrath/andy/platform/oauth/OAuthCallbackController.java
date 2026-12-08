package de.kirchrath.andy.platform.oauth;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import de.kirchrath.andy.platform.api.OAuthConnectionHandler;
import de.kirchrath.andy.platform.api.OAuthState;
import de.kirchrath.andy.platform.api.TenantContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Where the provider leads the browser back after the consent. The request carries no sign-in: the signed state names the
 * tenant, the purpose, what is connected and the member, and is checked before anything is changed; the handler of the purpose
 * completes the connection in the tenant.
 */
@RestController
@Tag(name = "OAuth")
public class OAuthCallbackController {

    private static final Logger LOG = LoggerFactory.getLogger(OAuthCallbackController.class);
    private static final String FAILED = "The connection failed.";

    private final OAuthState oauthState;
    private final TenantContext context;
    private final List<OAuthConnectionHandler> handlers;

    public OAuthCallbackController(OAuthState oauthState, TenantContext context, List<OAuthConnectionHandler> handlers) {
        this.oauthState = oauthState;
        this.context = context;
        this.handlers = handlers;
    }

    @GetMapping(path = "/oauth/callback", produces = MediaType.TEXT_PLAIN_VALUE)
    @Operation(
            operationId = "completeOAuthConnection",
            responses = {@ApiResponse(responseCode = "200"), @ApiResponse(responseCode = "400")})
    public ResponseEntity<String> completeConnection(@RequestParam(required = false) String code,
            @RequestParam(required = false) String state) {
        var tenantId = state == null ? Optional.<UUID>empty() : OAuthState.tenantOf(state);
        if (code == null || tenantId.isEmpty()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(FAILED);
        }
        try {
            context.runInTenant(tenantId.get(), () -> complete(state, code));
            return ResponseEntity.ok("The source or target is connected. You can close this window.");
        } catch (RuntimeException e) {
            LOG.warn("Connecting failed", e);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(FAILED);
        }
    }

    private void complete(String state, String code) {
        var content = oauthState.verify(state)
                .filter(found -> context.current().filter(found.tenantId()::equals).isPresent())
                .orElseThrow(() -> new IllegalArgumentException("The state is not valid"));
        handlers.stream().filter(handler -> handler.purpose().equals(content.purpose())).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Nothing is connected for " + content.purpose()))
                .complete(content, code);
    }
}
