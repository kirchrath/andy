package de.kirchrath.andy.source.inbound;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.source.outbound.OAuthState;
import de.kirchrath.andy.source.services.SourceApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Where the provider leads the browser back after the consent. The request carries no sign-in: the signed state names the
 * tenant, the source and the member, and is checked before anything is changed.
 */
@RestController
@Tag(name = "Sources")
public class SourceOAuthController {

    private static final Logger LOG = LoggerFactory.getLogger(SourceOAuthController.class);

    private final SourceApplicationService applicationService;
    private final TenantContext context;

    public SourceOAuthController(SourceApplicationService applicationService, TenantContext context) {
        this.applicationService = applicationService;
        this.context = context;
    }

    @GetMapping(path = "/oauth/callback", produces = MediaType.TEXT_PLAIN_VALUE)
    @Operation(
            operationId = "completeSourceConnection",
            responses = {@ApiResponse(responseCode = "200"), @ApiResponse(responseCode = "400")})
    public ResponseEntity<String> completeConnection(@RequestParam(required = false) String code,
            @RequestParam(required = false) String state) {
        var tenantId = state == null ? java.util.Optional.<java.util.UUID>empty() : OAuthState.tenantOf(state);
        if (code == null || tenantId.isEmpty()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("The source was not connected.");
        }
        try {
            context.runInTenant(tenantId.get(), () -> applicationService.completeConnection(state, code));
            return ResponseEntity.ok("The source is connected. You can close this window.");
        } catch (RuntimeException e) {
            LOG.warn("Connecting a source failed", e);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("The source was not connected.");
        }
    }
}
