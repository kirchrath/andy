package de.kirchrath.andy.ask.services;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.ask.config.AskProperties;
import de.kirchrath.andy.ask.dto.LifeAreaDto;

/** The system prompt of a question, with the time and the life area filled in. */
@Component
public class AskPromptFactory {

    private final AskProperties askProperties;
    private final TimeProvider timeProvider;

    public AskPromptFactory(AskProperties askProperties, TimeProvider timeProvider) {
        this.askProperties = askProperties;
        this.timeProvider = timeProvider;
    }

    public String systemPrompt(LifeAreaDto area) {
        var now = timeProvider.now().atZoneSameInstant(askProperties.timeZone());
        try (var in = askProperties.prompt().getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8)
                    .replace("{area}", area.name())
                    .replace("{now}", DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(now))
                    .replace("{today}", now.toLocalDate() + ", " + now.getDayOfWeek())
                    .replace("{zone}", askProperties.timeZone().getId());
        } catch (IOException exception) {
            throw new UncheckedIOException("Could not read the prompt " + askProperties.prompt(), exception);
        }
    }
}
