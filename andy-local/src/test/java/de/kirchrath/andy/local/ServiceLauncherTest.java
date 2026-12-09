package de.kirchrath.andy.local;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ServiceLauncherTest {

    @TempDir
    Path directory;

    @Test
    void thatAServiceWithTomcatShouldStartInItsOwnClassLoaderAndLeaveTheContextClassLoaderAlone() throws Exception {
        // given
        var jar = FixtureJar.create(directory.resolve("with.jar"), true);
        var port = LocalApplication.freePort();
        var before = Thread.currentThread().getContextClassLoader();

        // when
        ServiceLauncher.start(jar.toFile(), "--server.port=" + port);

        // then
        assertThat(Thread.currentThread().getContextClassLoader()).isSameAs(before);
        assertThat(get(port)).startsWith("GET|/x");
    }

    @Test
    void thatAServiceShouldSeeTheFilesBelowMetaInfAtTheRootOfItsJar() throws Exception {
        // given
        var jar = FixtureJar.create(directory.resolve("root.jar"), false);
        var port = LocalApplication.freePort();

        // when
        ServiceLauncher.start(jar.toFile(), "--server.port=" + port);

        // then
        assertThat(get(port)).endsWith("|root=true");
    }

    @Test
    void thatAServiceWithoutTomcatShouldStartToo() throws Exception {
        // given
        var jar = FixtureJar.create(directory.resolve("without.jar"), false);
        var port = LocalApplication.freePort();

        // when
        ServiceLauncher.start(jar.toFile(), "--server.port=" + port);

        // then
        assertThat(get(port)).startsWith("GET|/x");
    }

    private static String get(int port) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/x")).build();
        return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString()).body();
    }
}
