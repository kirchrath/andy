package de.kirchrath.andy.webpush.inbound;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import de.kirchrath.andy.platform.api.ServerEdition;
import de.kirchrath.andy.webpush.dto.WebPushKeyDto;
import de.kirchrath.andy.webpush.dto.WebPushSubscriptionDto;
import de.kirchrath.andy.webpush.services.WebPushApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/** The browsers of the signed-in member that take pushed notifications, in the tenant of the path (not a member: 404). */
@RestController
@ServerEdition
@RequestMapping("/t/{tenantId}/web-push")
@Tag(name = "Web Push")
public class WebPushController {

    private final WebPushApplicationService applicationService;

    public WebPushController(WebPushApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @GetMapping(path = "/key", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "getWebPushKey",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public WebPushKeyDto getWebPushKey(@PathVariable UUID tenantId) {
        return applicationService.publicKey();
    }

    @PutMapping(path = "/subscription", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "subscribeWebPush",
            responses = {
                @ApiResponse(responseCode = "204"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public void subscribeWebPush(@PathVariable UUID tenantId, @Valid @RequestBody WebPushSubscriptionDto subscription) {
        applicationService.subscribe(subscription);
    }

    @DeleteMapping("/subscription")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "unsubscribeWebPush",
            responses = {
                @ApiResponse(responseCode = "204"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public void unsubscribeWebPush(@PathVariable UUID tenantId, @RequestParam String endpoint) {
        applicationService.unsubscribe(endpoint);
    }
}
