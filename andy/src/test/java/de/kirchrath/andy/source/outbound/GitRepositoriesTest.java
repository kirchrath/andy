package de.kirchrath.andy.source.outbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;

import org.eclipse.jgit.api.Git;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.sun.net.httpserver.HttpServer;

import de.kirchrath.andy.source.exception.SourceFetchException;

class GitRepositoriesTest {

    private final GitRepositories repositories = new GitRepositories();

    @TempDir
    private Path directory;

    @Test
    void thatARepositoryWithoutCommitsShouldHaveNoDefaultBranch() throws Exception {
        // given
        Git.init().setDirectory(directory.toFile()).call().close();

        // when / then
        assertThatThrownBy(() -> repositories.head(directory.toUri(), "me", "token"))
                .isInstanceOfSatisfying(SourceFetchException.class, e -> assertThat(e.isAuthentication()).isFalse())
                .hasMessageContaining("no default branch");
    }

    @Test
    void thatAMissingRepositoryShouldResultIntoAFailureThatIsNoRefusedSignIn() {
        // when / then
        assertThatThrownBy(() -> repositories.head(directory.resolve("missing").toUri(), "me", "token"))
                .isInstanceOfSatisfying(SourceFetchException.class, e -> assertThat(e.isAuthentication()).isFalse());
        assertThatThrownBy(() -> repositories.read(directory.resolve("missing").toUri(), "me", "token"))
                .isInstanceOf(SourceFetchException.class);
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
            var url = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/repo.git");

            // when / then
            assertThatThrownBy(() -> repositories.head(url, "me", "wrong"))
                    .isInstanceOfSatisfying(SourceFetchException.class, e -> assertThat(e.isAuthentication()).isTrue());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void thatOnlyMarkdownFilesOutsideOfTheGitFolderShouldBeRead() throws Exception {
        // given
        try (var git = Git.init().setInitialBranch("main").setDirectory(directory.toFile()).call()) {
            Files.writeString(directory.resolve("A.MD"), " Upper \n");
            Files.writeString(directory.resolve("b.txt"), "text");
            git.add().addFilepattern(".").call();
            git.commit().setMessage("m").setAuthor("a", "a@a.test").setCommitter("a", "a@a.test").setSign(false).call();
        }

        // when
        var documents = repositories.read(directory.toUri(), "me", "token");

        // then
        assertThat(documents).containsExactly(new GitDocument("A.MD", "Upper"));
    }
}
