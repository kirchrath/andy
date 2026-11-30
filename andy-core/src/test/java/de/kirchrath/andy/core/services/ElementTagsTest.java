package de.kirchrath.andy.core.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Limit;

import de.kirchrath.andy.core.data.entity.CoreTag;
import de.kirchrath.andy.core.data.entity.LifeArea;
import de.kirchrath.andy.core.data.repository.CoreTagRepository;

class ElementTagsTest {

    private final CoreTagRepository repository = mock(CoreTagRepository.class);
    private final ElementTags elementTags = new ElementTags(repository);

    @Test
    void thatMessyTagsShouldResultIntoTrimmedLowercaseSingleSpacedUniqueTags() {
        // when
        var tags = elementTags.normalize(Arrays.asList(" #Tax ", "TAX", "work   trip", "##", "", null, "  ", "Health"));

        // then
        assertThat(tags).containsExactly("tax", "work trip", "health");
    }

    @Test
    void thatMoreThanFiveTagsShouldResultIntoTheFirstFive() {
        // when
        var tags = elementTags.normalize(List.of("a", "b", "c", "d", "e", "f", "g"));

        // then
        assertThat(tags).containsExactly("a", "b", "c", "d", "e");
    }

    @Test
    void thatATooLongTagShouldResultIntoACutTag() {
        // when
        var tags = elementTags.normalize(List.of("x".repeat(40), "y".repeat(29) + " zzz"));

        // then
        assertThat(tags).containsExactly("x".repeat(30), "y".repeat(29));
    }

    @Test
    void thatNoTagsShouldResultIntoNoTags() {
        // when / then
        assertThat(elementTags.normalize(null)).isEmpty();
        assertThat(elementTags.normalize(List.of())).isEmpty();
    }

    @Test
    void thatKnownTagsShouldResultIntoTheNamesOfTheAreaNewestFirst() {
        // given
        when(repository.findByAreaOrderByCreatedDateDesc(eq(LifeArea.WORK), any(Limit.class))).thenReturn(List.of(
                new CoreTag(null, LifeArea.WORK, "tax", null, null, null),
                new CoreTag(null, LifeArea.WORK, "budget", null, null, null)));

        // when / then
        assertThat(elementTags.known(LifeArea.WORK)).containsExactly("tax", "budget");
        verify(repository).findByAreaOrderByCreatedDateDesc(LifeArea.WORK, Limit.of(50));
    }

    @Test
    void thatLearningShouldSaveOnlyTagsOfTheAreaThatAreNew() {
        // given
        when(repository.existsByAreaAndName(LifeArea.WORK, "tax")).thenReturn(true);

        // when
        elementTags.learn(LifeArea.WORK, List.of("tax", "budget"));

        // then
        var saved = ArgumentCaptor.forClass(CoreTag.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().area()).isEqualTo(LifeArea.WORK);
        assertThat(saved.getValue().name()).isEqualTo("budget");
    }

    @Test
    void thatLearningNoTagsShouldSaveNothing() {
        // when
        elementTags.learn(LifeArea.WORK, List.of());

        // then
        verify(repository, never()).save(any());
    }

    @Test
    void thatLearningMoreThanTheMaximumOfTagsShouldSaveAllNormalizedOnes() {
        // given
        var tags = List.of(" #Tax ", "budget", "one", "two", "three", "four", "five", "Tax");

        // when
        elementTags.learn(LifeArea.PERSONAL, tags);

        // then
        var saved = ArgumentCaptor.forClass(CoreTag.class);
        verify(repository, times(7)).save(saved.capture());
        assertThat(saved.getAllValues()).extracting(CoreTag::name)
                .containsExactly("tax", "budget", "one", "two", "three", "four", "five");
    }

    @Test
    void thatLearningNullShouldSaveNothing() {
        // when
        elementTags.learn(LifeArea.WORK, null);

        // then
        verify(repository, never()).save(any());
    }
}
