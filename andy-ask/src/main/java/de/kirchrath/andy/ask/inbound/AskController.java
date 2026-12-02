package de.kirchrath.andy.ask.inbound;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import de.kirchrath.andy.ask.config.AskProperties;
import de.kirchrath.andy.ask.dto.AskEventDto;
import de.kirchrath.andy.ask.dto.AskRequestDto;
import de.kirchrath.andy.ask.dto.AskRoleDto;
import de.kirchrath.andy.ask.dto.AskStatusDto;
import de.kirchrath.andy.ask.services.AskApplicationService;
import de.kirchrath.andy.ask.services.AskQueryApplicationService;
import de.kirchrath.andy.ask.dto.LifeAreaDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("/ask")
public class AskController {

    private final AskApplicationService askApplicationService;
    private final AskQueryApplicationService askQueryApplicationService;
    private final AskProperties askProperties;
    private final AsyncTaskExecutor askExecutor;
    private final Duration streamTimeout;

    public AskController(
            AskApplicationService askApplicationService,
            AskQueryApplicationService askQueryApplicationService,
            AskProperties askProperties,
            @Qualifier("askExecutor") AsyncTaskExecutor askExecutor,
            @Value("${app.ask.stream-timeout}") Duration streamTimeout) {
        this.askApplicationService = askApplicationService;
        this.askQueryApplicationService = askQueryApplicationService;
        this.askProperties = askProperties;
        this.askExecutor = askExecutor;
        this.streamTimeout = streamTimeout;
    }

    /**
     * Answers the last message of the conversation as a stream of server-sent events, each the JSON of an {@link AskEventDto}.
     * The stream ends after {@code done} or {@code error}.
     */
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(
            operationId = "ask",
            responses = {
                @ApiResponse(
                        responseCode = "200",
                        content = @Content(mediaType = MediaType.TEXT_EVENT_STREAM_VALUE,
                                schema = @Schema(implementation = AskEventDto.class))),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content)
            })
    public SseEmitter ask(@Valid @RequestBody AskRequestDto request) {
        if (request.messages().getLast().role() != AskRoleDto.USER) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The last message must be a question of the user");
        }
        var emitter = new SseEmitter(streamTimeout.toMillis());
        askExecutor.execute(() -> {
            try {
                var sink = (java.util.function.Consumer<AskEventDto>) event -> send(emitter, event);
                var tools = new AskTools(request.area(), askQueryApplicationService, askProperties.maxToolCalls(), sink);
                askApplicationService.ask(request.area(), request.messages(), tools, sink);
                emitter.complete();
            } catch (RuntimeException exception) {
                // The reader has gone or the stream timed out; there is nobody to tell.
                log.debug("A question ended early", exception);
                emitter.completeWithError(exception);
            }
        });
        return emitter;
    }

    @GetMapping(path = "/status", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "getAskStatus",
            responses = {@ApiResponse(responseCode = "200"), @ApiResponse(responseCode = "401", content = @Content)})
    public AskStatusDto getAskStatus(@RequestParam LifeAreaDto area) {
        return new AskStatusDto(askApplicationService.isConfigured(area));
    }

    private static void send(SseEmitter emitter, AskEventDto event) {
        try {
            emitter.send(SseEmitter.event().data(event, MediaType.APPLICATION_JSON));
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
