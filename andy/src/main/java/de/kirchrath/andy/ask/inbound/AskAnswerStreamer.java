package de.kirchrath.andy.ask.inbound;

import java.io.IOException;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import de.kirchrath.andy.analysis.api.TenantChatModels;
import de.kirchrath.andy.ask.config.AskProperties;
import de.kirchrath.andy.ask.dto.AskRoleDto;
import de.kirchrath.andy.ask.dto.AskTokenDto;
import de.kirchrath.andy.ask.exception.AskNotConfiguredException;
import de.kirchrath.andy.ask.services.AskConversationApplicationService;
import de.kirchrath.andy.platform.api.TenantContext;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;

/**
 * Saves a question and sends the answer as server-sent events: {@code token} for every part, then {@code done} with the saved
 * answer and its sources, or {@code error} if there is none. The answer is saved when it is complete.
 */
@Component
public class AskAnswerStreamer {

    private static final Logger LOGGER = LoggerFactory.getLogger(AskAnswerStreamer.class);

    private final TenantChatModels chatModels;
    private final AskAssistant assistant;
    private final AskConversationApplicationService service;
    private final TenantContext context;
    private final AskProperties properties;

    public AskAnswerStreamer(TenantChatModels chatModels, AskAssistant assistant, AskConversationApplicationService service, TenantContext context,
            AskProperties properties) {
        this.chatModels = chatModels;
        this.assistant = assistant;
        this.service = service;
        this.context = context;
        this.properties = properties;
    }

    /** Must be called on the request thread, which has the tenant and the user. */
    public SseEmitter stream(UUID tenantId, UUID conversationId, String question) {
        var chat = chatModels.current().orElseThrow(AskNotConfiguredException::new);
        var history = service.history(conversationId).stream()
                .map(message -> new AskTurn(message.role() == AskRoleDto.MEMBER, message.content()))
                .toList();
        service.addQuestion(conversationId, question);
        var securityContext = SecurityContextHolder.getContext();
        var emitter = new SseEmitter(properties.timeout().plusSeconds(30).toMillis());
        var answer = assistant.ask(chat, tenantId, history, question, LocaleContextHolder.getLocale());
        var text = new StringBuffer();
        var subscription = answer.tokens()
                .publishOn(Schedulers.boundedElastic())
                .subscribe(
                        token -> {
                            text.append(token);
                            send(emitter, "token", new AskTokenDto(token));
                        },
                        error -> {
                            LOGGER.warn("The answer failed: {}", error.toString());
                            fail(emitter);
                        },
                        () -> finish(emitter, tenantId, conversationId, text.toString(), answer, securityContext));
        emitter.onCompletion(subscription::dispose);
        emitter.onTimeout(subscription::dispose);
        return emitter;
    }

    private void finish(SseEmitter emitter, UUID tenantId, UUID conversationId, String text, AskAssistant.Answer answer,
            org.springframework.security.core.context.SecurityContext securityContext) {
        if (text.isBlank()) {
            fail(emitter);
            return;
        }
        SecurityContextHolder.setContext(securityContext);
        try {
            var saved = context.callInTenant(tenantId, () -> service.addAnswer(conversationId, text, answer.sources().get()));
            send(emitter, "done", saved);
            emitter.complete();
        } catch (RuntimeException e) {
            LOGGER.warn("The answer could not be saved", e);
            fail(emitter);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private void fail(SseEmitter emitter) {
        send(emitter, "error", java.util.Map.of());
        emitter.complete();
    }

    private void send(SseEmitter emitter, String name, Object data) {
        try {
            emitter.send(SseEmitter.event().name(name).data(data));
        } catch (IOException | IllegalStateException e) {
            emitter.completeWithError(e);
        }
    }
}
