package de.kirchrath.andy.mail.outbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import de.kirchrath.andy.mail.exception.MailFileException;
import de.kirchrath.andy.mail.services.TimeProvider;

class MailDirectoryClientTest {

    private static final Instant NOW = Instant.parse("2026-11-29T12:00:00Z");

    private final MailDirectoryClient client = new MailDirectoryClient(new TimeProvider() {
        @Override
        public OffsetDateTime now() {
            return NOW.atZone(ZoneId.of("UTC")).toOffsetDateTime();
        }
    });

    @TempDir
    private Path directory;

    @Test
    void thatListingShouldResultIntoTheStableTextFilesByName() throws IOException {
        // given
        write("b.txt", NOW.minusSeconds(60));
        write("a.txt", NOW.minusSeconds(10));
        write("young.txt", NOW.minusSeconds(1));
        write("a.txt.crswap", NOW.minusSeconds(60));
        Files.createDirectory(directory.resolve("folder.txt"));

        // when
        var files = client.findFiles(directory, Duration.ofSeconds(5));

        // then
        assertThat(files).extracting(path -> path.getFileName().toString()).containsExactly("a.txt", "b.txt");
    }

    @Test
    void thatListingAMissingDirectoryShouldResultIntoAnException() {
        // when / then
        assertThatThrownBy(() -> client.findFiles(directory.resolve("missing"), Duration.ZERO))
                .isInstanceOf(MailFileException.class)
                .hasCauseInstanceOf(IOException.class);
    }

    @Test
    void thatReadingAFileShouldResultIntoItsContent() throws IOException {
        // given
        var path = write("a.txt", NOW);

        // when
        var file = client.read(path);

        // then
        assertThat(file.path()).isEqualTo(path);
        assertThat(file.content()).isEqualTo("text".getBytes());
    }

    @Test
    void thatReadingAMissingFileShouldResultIntoAnException() {
        // when / then
        assertThatThrownBy(() -> client.read(directory.resolve("missing.txt"))).isInstanceOf(MailFileException.class);
    }

    @Test
    void thatDeletingAFileShouldRemoveIt() throws IOException {
        // given
        var path = write("a.txt", NOW);

        // when
        client.delete(path);
        client.delete(path);

        // then
        assertThat(path).doesNotExist();
    }

    @Test
    void thatDeletingANonEmptyDirectoryShouldResultIntoAnException() throws IOException {
        // given
        var folder = Files.createDirectory(directory.resolve("folder"));
        write("folder/a.txt", NOW);

        // when / then
        assertThatThrownBy(() -> client.delete(folder)).isInstanceOf(MailFileException.class);
    }

    @Test
    void thatDeletingAfterTheCommitShouldDeleteOnlyWhenCommitted() throws IOException {
        // given
        var path = write("a.txt", NOW);
        TransactionSynchronizationManager.initSynchronization();
        try {
            client.deleteAfterCommit(path);
            var synchronizations = TransactionSynchronizationManager.getSynchronizations();
            assertThat(path).exists();

            // when
            synchronizations.forEach(TransactionSynchronization::afterCommit);

            // then
            assertThat(path).doesNotExist();
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void thatAFailedDeletionAfterTheCommitShouldNotFail() throws IOException {
        // given
        var folder = Files.createDirectory(directory.resolve("folder"));
        write("folder/a.txt", NOW);
        TransactionSynchronizationManager.initSynchronization();
        try {
            client.deleteAfterCommit(folder);

            // when / then
            TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
            assertThat(folder).exists();
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    private Path write(String name, Instant modified) throws IOException {
        var path = Files.writeString(directory.resolve(name), "text");
        Files.setLastModifiedTime(path, FileTime.from(modified));
        return path;
    }
}
