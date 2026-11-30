package de.kirchrath.andy.appointment.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;

import de.kirchrath.andy.appointment.data.repository.AppointmentTagRepository;

class AppointmentTagsTest {

    private final AppointmentTags appointmentTags = new AppointmentTags(mock(AppointmentTagRepository.class), mock(JdbcAggregateTemplate.class));

    @Test
    void thatMessyTagsShouldResultIntoTrimmedLowercaseSingleSpacedUniqueTags() {
        // when
        var tags = appointmentTags.normalize(Arrays.asList(" #Tax ", "TAX", "work   trip", "##", "", null, "  ", "Health"));

        // then
        assertThat(tags).containsExactly("tax", "work trip", "health");
    }

    @Test
    void thatMoreThanTheMaximumNumberOfTagsShouldResultIntoTheFirstOnes() {
        // given
        var many = java.util.stream.IntStream.range(0, 30).mapToObj(index -> "tag" + index).toList();

        // when / then
        assertThat(appointmentTags.normalize(many)).hasSize(AppointmentTags.MAX_TAGS).startsWith("tag0", "tag1");
    }

    @Test
    void thatATooLongTagShouldResultIntoACutTag() {
        // when
        var tags = appointmentTags.normalize(List.of("x".repeat(40), "y".repeat(29) + " zzz"));

        // then
        assertThat(tags).containsExactly("x".repeat(30), "y".repeat(29));
    }

    @Test
    void thatNoTagsShouldResultIntoNoTags() {
        // when / then
        assertThat(appointmentTags.normalize(null)).isEmpty();
        assertThat(appointmentTags.normalize(List.of())).isEmpty();
    }
}
