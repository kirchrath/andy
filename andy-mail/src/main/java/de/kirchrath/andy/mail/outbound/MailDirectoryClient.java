package de.kirchrath.andy.mail.outbound;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import lombok.extern.slf4j.Slf4j;
import de.kirchrath.andy.mail.exception.MailFileException;
import de.kirchrath.andy.mail.services.TimeProvider;

/** Reads and deletes the {@code *.txt} files of a mail directory. */
@Slf4j
@Component
public class MailDirectoryClient {

    private static final String SUFFIX = ".txt";

    private final TimeProvider timeProvider;

    public MailDirectoryClient(TimeProvider timeProvider) {
        this.timeProvider = timeProvider;
    }

    /** The files that were not changed within {@code stableAfter}, oldest first; files still being written wait. */
    public List<Path> findFiles(Path directory, Duration stableAfter) {
        var limit = timeProvider.now().toInstant().minus(stableAfter);
        try (var stream = Files.list(directory)) {
            var found = new ArrayList<Path>();
            for (var path : stream.filter(file -> file.getFileName().toString().endsWith(SUFFIX)).toList()) {
                if (Files.isRegularFile(path) && !Files.getLastModifiedTime(path).toInstant().isAfter(limit)) {
                    found.add(path);
                }
            }
            found.sort(Comparator.comparing(Path::getFileName));
            return List.copyOf(found);
        } catch (IOException exception) {
            throw new MailFileException("Cannot list " + directory, exception);
        }
    }

    public MailFile read(Path path) {
        try {
            return new MailFile(path, Files.readAllBytes(path));
        } catch (IOException exception) {
            throw new MailFileException("Cannot read " + path, exception);
        }
    }

    public void delete(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException exception) {
            throw new MailFileException("Cannot delete " + path, exception);
        }
    }

    /** Deletes the file once the current transaction is committed, so a rolled back email is not lost. */
    public void deleteAfterCommit(Path path) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    delete(path);
                } catch (MailFileException exception) {
                    log.warn("File {} could not be deleted, it is skipped as a duplicate next time", path, exception);
                }
            }
        });
    }
}
