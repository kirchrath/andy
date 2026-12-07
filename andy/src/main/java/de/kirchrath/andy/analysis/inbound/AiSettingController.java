package de.kirchrath.andy.analysis.inbound;

import java.security.Principal;
import java.util.UUID;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import de.kirchrath.andy.analysis.dto.AiSettingDto;
import de.kirchrath.andy.analysis.dto.AiSettingUpdateDto;
import de.kirchrath.andy.analysis.dto.AiTestResultDto;
import de.kirchrath.andy.analysis.services.AiSettingApplicationService;
import de.kirchrath.andy.platform.api.TenantMemberships;
import de.kirchrath.andy.platform.api.TenantRole;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/** The AI provider of a tenant, for its owners only; the tenant in the path is checked by the platform (404). */
@RestController
@RequestMapping("/t/{tenantId}/settings/ai")
@Tag(name = "AI setting")
public class AiSettingController {

    private final AiSettingApplicationService applicationService;
    private final TenantMemberships memberships;

    public AiSettingController(AiSettingApplicationService applicationService, TenantMemberships memberships) {
        this.applicationService = applicationService;
        this.memberships = memberships;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "getAiSetting",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "403", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public AiSettingDto getAiSetting(@PathVariable UUID tenantId, @Parameter(hidden = true) Principal principal) {
        return applicationService.get(role(principal, tenantId));
    }

    @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "saveAiSetting",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "403", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public AiSettingDto saveAiSetting(@PathVariable UUID tenantId, @Valid @RequestBody AiSettingUpdateDto update,
            @Parameter(hidden = true) Principal principal) {
        return applicationService.save(update, role(principal, tenantId));
    }

    @PostMapping(path = "/test", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "testAiSetting",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "403", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public AiTestResultDto testAiSetting(@PathVariable UUID tenantId, @Parameter(hidden = true) Principal principal) {
        return applicationService.test(role(principal, tenantId));
    }

    private TenantRole role(Principal principal, UUID tenantId) {
        return memberships.roleIn(principal, tenantId).orElseThrow();
    }
}
