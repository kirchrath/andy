package de.kirchrath.andy.ask.inbound;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import de.kirchrath.andy.ask.dto.AskConversationDetailDto;
import de.kirchrath.andy.ask.dto.AskConversationDto;
import de.kirchrath.andy.ask.dto.AskQuestionDto;
import de.kirchrath.andy.ask.services.AskConversationApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/** The conversations of the signed-in member in the tenant of the path (not a member: 404). */
@RestController
@RequestMapping("/t/{tenantId}/conversations")
@Tag(name = "Ask")
public class AskController {

    private final AskConversationApplicationService applicationService;
    private final AskAnswerStreamer streamer;

    public AskController(AskConversationApplicationService applicationService, AskAnswerStreamer streamer) {
        this.applicationService = applicationService;
        this.streamer = streamer;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "listConversations",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public List<AskConversationDto> listConversations(@PathVariable UUID tenantId) {
        return applicationService.list();
    }

    @PostMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            operationId = "createConversation",
            responses = {
                @ApiResponse(responseCode = "201"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public AskConversationDto createConversation(@PathVariable UUID tenantId) {
        return applicationService.create();
    }

    @GetMapping(path = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "getConversation",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public AskConversationDetailDto getConversation(@PathVariable UUID tenantId, @PathVariable UUID id) {
        return applicationService.get(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "deleteConversation",
            responses = {
                @ApiResponse(responseCode = "204"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public void deleteConversation(@PathVariable UUID tenantId, @PathVariable UUID id) {
        applicationService.delete(id);
    }

    /** The answer comes as server-sent events: {@code token} (text), then {@code done} (the saved answer) or {@code error}. 409: no AI provider. */
    @PostMapping(path = "/{id}/messages", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(
            operationId = "askQuestion",
            responses = {
                @ApiResponse(responseCode = "200", content = @Content(mediaType = MediaType.TEXT_EVENT_STREAM_VALUE, schema = @Schema(type = "string"))),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content),
                @ApiResponse(responseCode = "409", content = @Content)
            })
    public SseEmitter askQuestion(@PathVariable UUID tenantId, @PathVariable UUID id, @Valid @RequestBody AskQuestionDto question) {
        return streamer.stream(tenantId, id, question.text());
    }
}
