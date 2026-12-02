package de.kirchrath.andy.ask.services;

import java.util.List;
import java.util.function.Consumer;

import org.springframework.stereotype.Service;

import de.kirchrath.andy.ask.dto.AskEventDto;
import de.kirchrath.andy.ask.dto.AskToolSet;
import de.kirchrath.andy.ask.dto.AskMessageDto;
import de.kirchrath.andy.ask.dto.LifeAreaDto;

@Service
public class AskApplicationService {

    private final AskDomainService askDomainService;

    public AskApplicationService(AskDomainService askDomainService) {
        this.askDomainService = askDomainService;
    }

    /** Answers the last message; the pieces of the answer go to {@code sink} while the model writes it. */
    public void ask(LifeAreaDto area, List<AskMessageDto> messages, AskToolSet tools, Consumer<AskEventDto> sink) {
        askDomainService.ask(area, messages, tools, sink);
    }

    public boolean isConfigured(LifeAreaDto area) {
        return askDomainService.isConfigured(area);
    }
}
