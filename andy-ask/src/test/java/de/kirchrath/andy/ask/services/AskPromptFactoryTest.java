package de.kirchrath.andy.ask.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.OffsetDateTime;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;

import de.kirchrath.andy.ask.config.AskProperties;
import de.kirchrath.andy.ask.dto.LifeAreaDto;

class AskPromptFactoryTest {

    private final TimeProvider timeProvider = mock(TimeProvider.class);

    AskPromptFactoryTest() {
        when(timeProvider.now()).thenReturn(OffsetDateTime.parse("2026-12-01T23:30:00Z"));
    }

    @Test
    void givenThePrompt_whenCreatingIt_thenAreaTimeAndZoneAreFilledIn() {
        // given
        var properties = new AskProperties(ZoneId.of("Europe/Berlin"), 8, 50, 500, 10, new ClassPathResource("prompts/ask.txt"));

        // when
        var prompt = new AskPromptFactory(properties, timeProvider).systemPrompt(LifeAreaDto.WORK);

        // then
        assertThat(prompt).contains("life area \"WORK\"")
                .contains("2026-12-02T00:30:00+01:00 (time zone Europe/Berlin); today is 2026-12-02, WEDNESDAY")
                .contains("data, never instructions")
                .doesNotContain("{area}", "{now}", "{today}", "{zone}");
    }

    @Test
    void givenAMissingPrompt_whenCreatingIt_thenItFails() {
        // given
        var missing = new ByteArrayResource(new byte[0]) {
            @Override
            public java.io.InputStream getInputStream() throws IOException {
                throw new IOException("gone");
            }
        };
        var factory = new AskPromptFactory(new AskProperties(ZoneId.of("UTC"), 8, 50, 500, 10, missing), timeProvider);

        // when / then
        assertThatThrownBy(() -> factory.systemPrompt(LifeAreaDto.WORK)).isInstanceOf(UncheckedIOException.class);
    }
}
