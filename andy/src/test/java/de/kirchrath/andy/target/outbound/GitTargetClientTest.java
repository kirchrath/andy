package de.kirchrath.andy.target.outbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import org.eclipse.jgit.api.Git;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.sun.net.httpserver.HttpServer;

import de.kirchrath.andy.target.config.TargetProperties;
import de.kirchrath.andy.target.exception.TargetFailureException;
import de.kirchrath.andy.target.outbound.GitTargetClient.GitFile;

class GitTargetClientTest {

    private final GitTargetClient client = new GitTargetClient(new TargetProperties(Duration.ofSeconds(10), false, 50,
            Duration.ofMinutes(1), Duration.ofHours(1), "https://andy.test"));

    @TempDir
    private Path directory;

    private GitTargetAccount account(Path repository) {
        return new GitTargetAccount("Notes", repository.toUri(), "me", "token");
    }

    /** A bare repository with one commit on {@code main}. */
    private Path bare() throws Exception {
        var bare = directory.resolve("bare.git");
        Git.init().setBare(true).setInitialBranch("master").setDirectory(bare.toFile()).call().close();
        try (var git = Git.init().setInitialBranch("master").setDirectory(directory.resolve("seed").toFile()).call()) {
            Files.writeString(directory.resolve("seed/README.md"), "seed");
            git.add().addFilepattern(".").call();
            git.commit().setMessage("seed").setAuthor("a", "a@a.test").setCommitter("a", "a@a.test").setSign(false).call();
            git.push().setRemote(bare.toUri().toString()).add("refs/heads/master").call();
        }
        return bare;
    }

    private String read(Path bare, String name) throws Exception {
        var check = directory.resolve("check-" + System.nanoTime());
        try (var git = Git.cloneRepository().setURI(bare.toUri().toString()).setDirectory(check.toFile()).call()) {
            var file = check.resolve(name);
            return Files.exists(file) ? Files.readString(file) : null;
        }
    }

    @Test
    void thatFilesShouldBeWrittenInOneCommitAndChangedOnesReplaced() throws Exception {
        // given
        var bare = bare();

        // when
        var first = client.write(account(bare), List.of(new GitFile("a.md", "A", false), new GitFile("b.md", "B", false)));
        var second = client.write(account(bare), List.of(new GitFile("a.md", "A2", true)));
        var unchanged = client.write(account(bare), List.of(new GitFile("a.md", "A2", true)));

        // then
        assertThat(first).containsEntry("a.md", true).containsEntry("b.md", true);
        assertThat(second).containsEntry("a.md", true);
        assertThat(unchanged).containsEntry("a.md", true);
        assertThat(read(bare, "a.md")).isEqualTo("A2");
        assertThat(read(bare, "b.md")).isEqualTo("B");
        assertThat(read(bare, "README.md")).isEqualTo("seed");
        try (var git = Git.open(bare.toFile())) {
            assertThat(git.log().call()).hasSize(3);
        }
    }

    @Test
    void thatAFileThatMustExistButIsMissingShouldNotBeWrittenAndNothingBeCommitted() throws Exception {
        // given
        var bare = bare();

        // when
        var stored = client.write(account(bare), List.of(new GitFile("gone.md", "A", true)));

        // then
        assertThat(stored).containsEntry("gone.md", false);
        assertThat(read(bare, "gone.md")).isNull();
        try (var git = Git.open(bare.toFile())) {
            assertThat(git.log().call()).hasSize(1);
        }
    }

    @Test
    void thatAnEmptyRepositoryShouldTakeTheFirstFiles() throws Exception {
        // given
        var bare = directory.resolve("empty.git");
        Git.init().setBare(true).setInitialBranch("master").setDirectory(bare.toFile()).call().close();

        // when / then
        assertThat(client.write(account(bare), List.of(new GitFile("a.md", "A", false)))).containsEntry("a.md", true);
        assertThat(read(bare, "a.md")).isEqualTo("A");
    }

    @Test
    void thatAPushThatTheRepositoryDidNotTakeShouldBeAFailureWithoutRefusedSignIn() {
        // when / then
        var account = account(directory);
        assertThatCode(() -> GitTargetClient.checkUpdate(account, org.eclipse.jgit.transport.RemoteRefUpdate.Status.OK))
                .doesNotThrowAnyException();
        assertThatCode(() -> GitTargetClient.checkUpdate(account, org.eclipse.jgit.transport.RemoteRefUpdate.Status.UP_TO_DATE))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> GitTargetClient.checkUpdate(account,
                org.eclipse.jgit.transport.RemoteRefUpdate.Status.REJECTED_NONFASTFORWARD))
                .isInstanceOfSatisfying(TargetFailureException.class, e -> assertThat(e.isAuthentication()).isFalse())
                .hasMessageContaining("refused the push");
    }

    @Test
    void thatAMissingRepositoryOrAnUnwritableNameShouldBeAFailure() throws Exception {
        // when / then
        var missing = account(directory.resolve("missing.git"));
        assertThatThrownBy(() -> client.check(missing)).isInstanceOf(TargetFailureException.class);
        assertThatThrownBy(() -> client.write(missing, List.of(new GitFile("a.md", "A", false))))
                .isInstanceOfSatisfying(TargetFailureException.class, e -> assertThat(e.isAuthentication()).isFalse());
        var bare = bare();
        assertThatThrownBy(() -> client.write(account(bare), List.of(new GitFile("no/such/folder.md", "A", false))))
                .isInstanceOf(TargetFailureException.class).hasMessageContaining("cannot be written");
        assertThatCode(() -> client.check(account(bare))).doesNotThrowAnyException();
        assertThat(account(bare).toString()).doesNotContain("token");
    }

    @Test
    void thatARefusedTokenShouldBeASignInFailure() throws Exception {
        // given
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            exchange.getResponseHeaders().add("WWW-Authenticate", "Basic realm=\"git\"");
            exchange.sendResponseHeaders(401, -1);
            exchange.close();
        });
        server.start();
        try {
            var account = new GitTargetAccount("Notes", URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/r.git"),
                    "me", "wrong");

            // when / then
            assertThatThrownBy(() -> client.check(account)).isInstanceOfSatisfying(TargetFailureException.class,
                    e -> assertThat(e.isAuthentication()).isTrue());
            assertThatThrownBy(() -> client.write(account, List.of(new GitFile("a.md", "A", false))))
                    .isInstanceOfSatisfying(TargetFailureException.class, e -> assertThat(e.isAuthentication()).isTrue());
        } finally {
            server.stop(0);
        }
    }
}
