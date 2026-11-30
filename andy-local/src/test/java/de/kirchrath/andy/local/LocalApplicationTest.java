package de.kirchrath.andy.local;

import static org.assertj.core.api.Assertions.assertThat;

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

    @BeforeAll
    static void start(@TempDir(cleanup = org.junit.jupiter.api.io.CleanupMode.NEVER) Path directory) throws Exception {
        var services = Files.createDirectories(directory.resolve("services"));
        FixtureJar.create(services.resolve("andy-fixture.jar"), true);
        var frontend = Files.createDirectories(directory.resolve("frontend"));
        Files.writeString(frontend.resolve("index.html"), "<html>andy</html>");
        port = LocalApplication.freePort();

        // when
        LocalApplication.main(new String[] {
            "--data=" + directory.resolve("data"),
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
        assertThat(LocalApplication.services(java.util.Map.of())).startsWith("core", "task").hasSize(9);
        assertThat(LocalApplication.services(java.util.Map.of("only", "task,graph"))).containsExactly("task", "graph");
    }

    @Test
    void thatTheCoreShouldGetAPlaceholderProviderForBothLifeAreas() {
        // when
        var core = LocalApplication.arguments("core", 1, "t", "jdbc:postgresql://x/y?a=b");
        var task = LocalApplication.arguments("task", 1, "t", "jdbc:postgresql://x/y");

        // then
        assertThat(core).contains("--app.ai.areas.PERSONAL=local", "--app.ai.areas.WORK=local");
        assertThat(core).contains("--spring.datasource.url=jdbc:postgresql://x/y?a=b&currentSchema=andy_core");
        assertThat(task).noneMatch(argument -> argument.startsWith("--app.ai"));
        assertThat(task).contains("--spring.datasource.url=jdbc:postgresql://x/y?currentSchema=andy_task");
    }
}
