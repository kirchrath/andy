package de.kirchrath.andy.ask.services;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;

import de.kirchrath.andy.ask.dto.AskConversationDetailDto;
import de.kirchrath.andy.ask.dto.AskConversationDto;
import de.kirchrath.andy.ask.dto.AskMessageDto;

@Service
public class AskConversationApplicationService {

    private final AskConversationDomainService domainService;

    public AskConversationApplicationService(AskConversationDomainService domainService) {
        this.domainService = domainService;
    }

    public List<AskConversationDto> list() {
        return domainService.list();
    }

    public AskConversationDto create() {
        return domainService.create();
    }

    public AskConversationDetailDto get(UUID id) {
        return domainService.get(id);
    }

    public void delete(UUID id) {
        domainService.delete(id);
    }

    public List<AskMessageDto> history(UUID conversationId) {
        return domainService.history(conversationId);
    }

    public AskMessageDto addQuestion(UUID conversationId, String text) {
        return domainService.addQuestion(conversationId, text);
    }

    public AskMessageDto addAnswer(UUID conversationId, String text, List<UUID> sources) {
        return domainService.addAnswer(conversationId, text, sources);
    }
}
