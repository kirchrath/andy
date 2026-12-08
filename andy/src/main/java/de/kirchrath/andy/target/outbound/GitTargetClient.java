package de.kirchrath.andy.target.outbound;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.eclipse.jgit.api.errors.TransportException;
import org.eclipse.jgit.transport.RemoteRefUpdate;
import org.eclipse.jgit.transport.UsernamePasswordCredentialsProvider;
import org.springframework.stereotype.Component;
import org.springframework.util.FileSystemUtils;

import de.kirchrath.andy.target.config.TargetProperties;
import de.kirchrath.andy.target.exception.TargetFailureException;

/**
 * Writes files to the default branch of a Git repository (HTTPS with a token, JGit, no git program): the latest commit is cloned
 * flat to a temporary folder, the files are written, one commit is made for all of them and pushed. A push that is rejected
 * (the repository changed meanwhile) is a failure, so the files are written again at the next run.
 */
@Component
public class GitTargetClient {

    private static final String AUTHOR = "Andy";
    private static final String AUTHOR_MAIL = "andy@andy.invalid";

    private final TargetProperties properties;

    public GitTargetClient(TargetProperties properties) {
        this.properties = properties;
    }

    /** A file for the root folder of the repository; with {@code mustExist} it only replaces a file that is there. */
    public record GitFile(String name, String content, boolean mustExist) {
    }

    /** Asks the repository for its branches, to show the member whether the target works; writes nothing. */
    public void check(GitTargetAccount account) {
        try {
            Git.lsRemoteRepository().setRemote(account.url().toString()).setHeads(true).setTags(false)
                    .setTimeout(seconds()).setCredentialsProvider(credentials(account)).call();
        } catch (GitAPIException e) {
            throw failure(account, e);
        }
    }

    /** Whether each file was written; a file that must exist and does not was deleted in the repository and is not written. */
    public Map<String, Boolean> write(GitTargetAccount account, List<GitFile> files) {
        var directory = Path.of(System.getProperty("java.io.tmpdir"), "andy-target-" + UUID.randomUUID());
        try (var git = Git.cloneRepository().setURI(account.url().toString()).setDirectory(directory.toFile()).setDepth(1)
                .setTimeout(seconds()).setCredentialsProvider(credentials(account)).call()) {
            var stored = new LinkedHashMap<String, Boolean>();
            for (var file : files) {
                var path = directory.resolve(file.name());
                var exists = Files.exists(path);
                stored.put(file.name(), exists || !file.mustExist());
                if (exists || !file.mustExist()) {
                    Files.writeString(path, file.content(), StandardCharsets.UTF_8);
                }
            }
            git.add().addFilepattern(".").call();
            if (!git.status().call().isClean()) {
                git.commit().setMessage("Update notes from Andy").setAuthor(AUTHOR, AUTHOR_MAIL)
                        .setCommitter(AUTHOR, AUTHOR_MAIL).setSign(false).call();
                var results = git.push().setRemote("origin").add(git.getRepository().getFullBranch()).setTimeout(seconds())
                        .setCredentialsProvider(credentials(account)).call();
                for (var result : results) {
                    for (var update : result.getRemoteUpdates()) {
                        checkUpdate(account, update.getStatus());
                    }
                }
            }
            return stored;
        } catch (GitAPIException e) {
            throw failure(account, e);
        } catch (IOException e) {
            throw new TargetFailureException("The repository of " + account.name() + " cannot be written", e);
        } finally {
            FileSystemUtils.deleteRecursively(directory.toFile());
        }
    }

    /** An update the repository did not take (for example because it changed meanwhile) is a failure; it is tried again. */
    static void checkUpdate(GitTargetAccount account, RemoteRefUpdate.Status status) {
        if (status != RemoteRefUpdate.Status.OK && status != RemoteRefUpdate.Status.UP_TO_DATE) {
            throw new TargetFailureException("The repository of " + account.name() + " refused the push: " + status, false);
        }
    }

    private int seconds() {
        return (int) properties.timeout().toSeconds();
    }

    private static UsernamePasswordCredentialsProvider credentials(GitTargetAccount account) {
        return new UsernamePasswordCredentialsProvider(account.username(), account.password());
    }

    private static TargetFailureException failure(GitTargetAccount account, GitAPIException e) {
        var refused = e instanceof TransportException && String.valueOf(e.getMessage()).contains("not authorized");
        return new TargetFailureException("The repository of " + account.name() + " cannot be used: " + e.getMessage(), refused);
    }
}
