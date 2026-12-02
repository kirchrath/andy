package de.kirchrath.andy.core.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.core.data.entity.LifeArea;
import de.kirchrath.andy.platform.ai.AiProperties;

class AiAreasTest {

    @Test
    void thatThePlatformKnowsEveryLifeAreaByName() {
        // when / then
        assertThat(AiProperties.AREAS)
                .containsExactlyInAnyOrderElementsOf(Arrays.stream(LifeArea.values()).map(Enum::name).toList());
    }
}
