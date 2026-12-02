package de.kirchrath.andy.local;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocalApplicationTest {

    private static final String TOKEN = "test-token";

    private static int port;
    private static Path data;

    @BeforeAll
    static void start(@TempDir(cleanup = org.junit.jupiter.api.io.CleanupMode.NEVER) Path directory) throws Exception {
        data = directory.resolve("data");
        var services = Files.createDirectories(directory.resolve("services"));
        FixtureJar.create(services.resolve("andy-fixture.jar"), true);
        var frontend = Files.createDirectories(directory.resolve("frontend"));
        Files.writeString(frontend.resolve("index.html"), "<html>andy</html>");
        port = LocalApplication.freePort();

        // when
        LocalApplication.main(new String[] {
            "--data=" + data,
            "--services=" + services,
            "--frontend=" + frontend,
            "--only=fixture",
            "--token=" + TOKEN,
            "--port=" + port,
        });
    }

    private static HttpResponse<String> get(String path) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).build();
        return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void thatAServiceShouldBeStartedWithTheLocalModeTokenAndASchemaOfItsOwn() throws Exception {
        // when
        var response = get("/api/andy-fixture/things");

        // then
        assertThat(response.statusCode()).isEqualTo(201);
        assertThat(response.body())
                .contains("--andy.mode=local")
                .contains("--andy.security.local-token=" + TOKEN)
                .contains("currentSchema=andy_fixture")
                .contains("--server.address=127.0.0.1");
    }

    @Test
    void thatTheDatabaseShouldAskForItsRandomPasswordAfterTheStart() throws Exception {
        // given
        var password = Files.readString(data.resolve("postgres.password")).strip();
        var pidFile = Files.readAllLines(data.resolve("postgres").resolve("postmaster.pid"));
        var url = "jdbc:postgresql://127.0.0.1:" + pidFile.get(3).strip() + "/postgres";

        // when / then
        assertThat(password).hasSizeGreaterThan(30);
        assertThatThrownBy(() -> java.sql.DriverManager.getConnection(url, "postgres", "wrong"))
                .hasMessageContaining("password authentication failed");
        assertThatThrownBy(() -> java.sql.DriverManager.getConnection(url, "postgres", ""))
                .isInstanceOf(java.sql.SQLException.class);
        try (var connection = java.sql.DriverManager.getConnection(url, "postgres", password)) {
            assertThat(connection.isValid(5)).isTrue();
        }
    }

    @Test
    void thatTheUserInterfaceShouldBeServedOnTheSamePort() throws Exception {
        // when
        var response = get("/some/route");

        // then
        assertThat(response.body()).isEqualTo("<html>andy</html>");
    }

    @Test
    void thatTheOptionsShouldBeReadAndAnUnnamedTokenShouldBeRandom() {
        // when / then
        assertThat(LocalApplication.options(new String[] {"--a=b=c", "--flag", "x=y"})).containsOnly(
                java.util.Map.entry("a", "b=c"));
        assertThat(LocalApplication.randomToken()).hasSizeGreaterThan(30).isNotEqualTo(LocalApplication.randomToken());
    }

    @Test
    void thatWithoutOnlyAllServicesShouldStartInTheirOrder() {
        // when / then
        assertThat(LocalApplication.services(java.util.Map.of())).startsWith("core", "task").endsWith("graph", "ask", "invoice", "contract", "shopping").hasSize(13);
        assertThat(LocalApplication.services(java.util.Map.of("only", "task,graph"))).containsExactly("task", "graph");
    }

    @Test
    void thatTheArgumentsShouldPutTheServiceIntoItsOwnSchemaOfTheDatabase() {
        // when
        var withQuery = LocalApplication.arguments("core", 1, "t", "jdbc:postgresql://x/y?a=b", "pw");
        var withoutQuery = LocalApplication.arguments("task", 1, "t", "jdbc:postgresql://x/y", "pw");

        // then
        assertThat(withQuery).contains("--spring.datasource.url=jdbc:postgresql://x/y?a=b&currentSchema=andy_core");
        assertThat(withQuery).contains("--spring.datasource.username=postgres", "--spring.datasource.password=pw");
        assertThat(withoutQuery).contains("--spring.datasource.url=jdbc:postgresql://x/y?currentSchema=andy_task");
    }
}
