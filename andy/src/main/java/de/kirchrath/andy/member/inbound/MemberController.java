package de.kirchrath.andy.member.inbound;

import java.security.Principal;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import de.kirchrath.andy.member.dto.MemberInviteDto;
import de.kirchrath.andy.member.dto.MemberListDto;
import de.kirchrath.andy.platform.api.ResourceReferenceDto;
import de.kirchrath.andy.member.services.MemberApplicationService;
import de.kirchrath.andy.platform.api.ServerEdition;
import de.kirchrath.andy.platform.api.TenantMemberships;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/** The members of a tenant; the tenant in the path is checked by the platform (not a member: 404). */
@ServerEdition
@RestController
@RequestMapping("/t/{tenantId}/members")
@Tag(name = "Members")
public class MemberController {

    private final MemberApplicationService memberApplicationService;
    private final TenantMemberships memberships;

    public MemberController(MemberApplicationService memberApplicationService, TenantMemberships memberships) {
        this.memberApplicationService = memberApplicationService;
        this.memberships = memberships;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "listMembers",
            parameters = {
                @Parameter(name = "page", in = ParameterIn.QUERY,
                        schema = @Schema(type = "integer", minimum = "0", defaultValue = "0")),
                @Parameter(name = "size", in = ParameterIn.QUERY, schema = @Schema(type = "integer", minimum = "1"))
            },
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public MemberListDto listMembers(@PathVariable UUID tenantId, @Parameter(hidden = true) Pageable pageable) {
        return memberApplicationService.list(pageable);
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            operationId = "inviteMember",
            responses = {
                @ApiResponse(responseCode = "201"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "403", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content),
                @ApiResponse(responseCode = "409", content = @Content)
            })
    public ResourceReferenceDto inviteMember(@PathVariable UUID tenantId, @Valid @RequestBody MemberInviteDto invite,
            @Parameter(hidden = true) Principal principal) {
        return memberApplicationService.invite(invite, memberships.roleIn(principal, tenantId).orElseThrow());
    }
}
