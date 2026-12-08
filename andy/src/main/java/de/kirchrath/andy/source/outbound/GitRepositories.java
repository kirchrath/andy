package de.kirchrath.andy.source.outbound;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.eclipse.jgit.api.errors.TransportException;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.transport.UsernamePasswordCredentialsProvider;
import org.springframework.stereotype.Component;
import org.springframework.util.FileSystemUtils;

import de.kirchrath.andy.source.exception.SourceFetchException;

/** Reads the Markdown files of a Git repository (HTTPS with a token), without a git program. */
@Component
public class GitRepositories {

    static final long MAX_FILE_BYTES = 1_000_000;
    static final int MAX_FILES = 1000;

    /** The commit the default branch points to; it tells whether the repository changed without cloning it. */
    public String head(URI url, String username, String token) {
        try {
            var refs = Git.lsRemoteRepository().setRemote(url.toString()).setHeads(false).setTags(false)
                    .setCredentialsProvider(new UsernamePasswordCredentialsProvider(username, token)).callAsMap();
            return Optional.ofNullable(refs.get(Constants.HEAD)).map(Ref::getObjectId).map(ObjectId::name)
                    .orElseThrow(() -> new SourceFetchException("The repository has no default branch", false));
        } catch (GitAPIException e) {
            throw failure(e);
        }
    }

    /** All {@code .md} files of the default branch (the latest commit only); larger files and further files are skipped. */
    public List<GitDocument> read(URI url, String username, String token) {
        var directory = Path.of(System.getProperty("java.io.tmpdir"), "andy-git-" + UUID.randomUUID());
        try (var git = Git.cloneRepository().setURI(url.toString()).setDirectory(directory.toFile()).setDepth(1)
                .setCredentialsProvider(new UsernamePasswordCredentialsProvider(username, token)).call()) {
            return documents(directory);
        } catch (GitAPIException e) {
            throw failure(e);
        } catch (IOException e) {
            throw new SourceFetchException("The repository cannot be read", e);
        } finally {
            FileSystemUtils.deleteRecursively(directory.toFile());
        }
    }

    private static List<GitDocument> documents(Path directory) throws IOException {
        var documents = new ArrayList<GitDocument>();
        try (Stream<Path> files = Files.walk(directory)) {
            var markdown = files.filter(file -> !directory.relativize(file).startsWith(".git"))
                    .filter(file -> file.getFileName().toString().toLowerCase().endsWith(".md"))
                    .filter(Files::isRegularFile).sorted().limit(MAX_FILES).toList();
            for (var file : markdown) {
                if (Files.size(file) <= MAX_FILE_BYTES) {
                    var text = Files.readString(file, StandardCharsets.UTF_8).strip();
                    if (!text.isEmpty()) {
                        documents.add(new GitDocument(directory.relativize(file).toString(), text));
                    }
                }
            }
        }
        return documents;
    }

    private static SourceFetchException failure(GitAPIException e) {
        var refused = e instanceof TransportException && String.valueOf(e.getMessage()).contains("not authorized");
        return new SourceFetchException("The repository cannot be read: " + e.getMessage(), refused);
    }
}
