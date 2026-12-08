package de.kirchrath.andy.document.converter;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DocumentConverterTest {

    @Test
    void thatTheNameShouldBeWithoutPathAndAtMost255CharactersAndNeverEmpty() {
        // when / then
        assertThat(DocumentConverter.nameOf("C:\\Users\\me\\bill.pdf")).isEqualTo("bill.pdf");
        assertThat(DocumentConverter.nameOf("../../etc/passwd")).isEqualTo("passwd");
        assertThat(DocumentConverter.nameOf(" a b.pdf ")).isEqualTo("a b.pdf");
        assertThat(DocumentConverter.nameOf("x".repeat(300))).hasSize(255);
        assertThat(DocumentConverter.nameOf(null)).isEqualTo("document");
        assertThat(DocumentConverter.nameOf("dir/")).isEqualTo("document");
        assertThat(DocumentConverter.nameOf("  ")).isEqualTo("document");
    }

    @Test
    void thatTheTypeShouldBeKeptShortenedOrReplacedByTheGenericOne() {
        // when / then
        assertThat(DocumentConverter.typeOf(" application/pdf ")).isEqualTo("application/pdf");
        assertThat(DocumentConverter.typeOf("x".repeat(300))).hasSize(200);
        assertThat(DocumentConverter.typeOf(null)).isEqualTo("application/octet-stream");
        assertThat(DocumentConverter.typeOf(" ")).isEqualTo("application/octet-stream");
    }
}
