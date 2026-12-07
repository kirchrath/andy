package de.kirchrath.andy.platform.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

class TagNamesTest {

    @Test
    void thatNoTagsShouldResultIntoAnEmptyList() throws Exception {
        // given
        var constructor = TagNames.class.getDeclaredConstructor();
        constructor.setAccessible(true);

        // when / then
        assertThat(TagNames.normalize(null, 5)).isEmpty();
        assertThat(constructor.newInstance()).isNotNull();
    }

    @Test
    void thatTagsShouldBeTrimmedLowercasedWithoutHashAndDuplicatesAndCutToTheLimits() {
        // given
        var tags = Arrays.asList(" Work ", "#NAS", "work", "  ", "##", null, "Two   Words", "x".repeat(40) + " tail", "c", "d");

        // when
        var normalized = TagNames.normalize(tags, 5);

        // then
        assertThat(normalized).containsExactly("work", "nas", "two words", "x".repeat(30), "c");
        assertThat(TagNames.normalize(List.of("a", "b"), 5)).containsExactly("a", "b");
    }
}
