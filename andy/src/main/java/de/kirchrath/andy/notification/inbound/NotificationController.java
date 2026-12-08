package de.kirchrath.andy.notification.inbound;

import java.util.UUID;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import de.kirchrath.andy.notification.dto.NotificationListDto;
import de.kirchrath.andy.notification.services.NotificationApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

/** The open notifications of the signed-in member in the tenant of the path (not a member: 404). */
@RestController
@RequestMapping("/t/{tenantId}/notifications")
@Tag(name = "Notifications")
public class NotificationController {

    private final NotificationApplicationService applicationService;

    public NotificationController(NotificationApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "listNotifications",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public NotificationListDto listNotifications(@PathVariable UUID tenantId) {
        return applicationService.list();
    }
}
