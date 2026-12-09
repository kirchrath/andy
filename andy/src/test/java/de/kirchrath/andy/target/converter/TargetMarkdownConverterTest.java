package de.kirchrath.andy.target.converter;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.target.dto.TargetElement;

class TargetMarkdownConverterTest {

    private static final UUID ID = UUID.fromString("0ebc049a-26c9-4da6-a46c-faf75d297635");
    private final TargetMarkdownConverter converter = new TargetMarkdownConverter();

    private static TargetElement note(String title, String summary, List<String> tags, boolean archived) {
        return new TargetElement(ID, 3, title, summary, "https://andy.test/t/1/notes/" + ID, null, null, false, null, false, null,
                null, false, null, tags, archived, false);
    }

    @Test
    void thatANoteShouldBecomeAFileWithFrontMatterTitleSummaryAndLink() {
        // when
        var content = converter.toContent(note("Ideas\nfor home", " Build a shelf. ", List.of("home", "a\"b\\c"), false));

        // then
        assertThat(content).isEqualTo("""
                ---
                andy-id: 0ebc049a-26c9-4da6-a46c-faf75d297635
                andy-version: 3
                tags: ["home", "a\\"b\\\\c"]
                status: active
                ---

                # Ideas for home

                Build a shelf.

                [Open in Andy](https://andy.test/t/1/notes/0ebc049a-26c9-4da6-a46c-faf75d297635)
                """);
    }

    @Test
    void thatAnArchivedNoteWithoutSummaryOrTagsShouldSayArchivedAndLeaveThemOut() {
        // when
        var content = converter.toContent(note("Old", " ", null, true));

        // then
        assertThat(content).contains("tags: []\nstatus: archived\n---\n\n# Old\n\n[Open in Andy]");
        assertThat(converter.toContent(note("Old", null, List.of(), false))).doesNotContain("null");
    }

    @Test
    void thatTheNameOfTheFileShouldBeTheCleanTitleAndTheShortId() {
        // when / then
        assertThat(converter.fileName(note("Ideas: for/home?", null, null, false))).isEqualTo("Ideas for home-0ebc049a.md");
        assertThat(converter.fileName(note("***", null, null, false))).isEqualTo("note-0ebc049a.md");
        assertThat(converter.fileName(note("x".repeat(200), null, null, false))).isEqualTo("x".repeat(80) + "-0ebc049a.md");
    }
}
