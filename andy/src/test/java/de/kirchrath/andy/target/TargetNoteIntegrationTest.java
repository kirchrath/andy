package de.kirchrath.andy.target;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import org.eclipse.jgit.api.Git;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.sun.net.httpserver.HttpServer;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.notification.data.repository.NotificationRepository;
import de.kirchrath.andy.platform.api.NotificationKind;
import de.kirchrath.andy.platform.api.Push;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.api.TenantEncryption;
import de.kirchrath.andy.target.data.entity.Target;
import de.kirchrath.andy.target.data.entity.TargetKind;
import de.kirchrath.andy.target.data.entity.TargetSync;
import de.kirchrath.andy.target.data.entity.TargetSyncStatus;
import de.kirchrath.andy.target.data.entity.TargetType;
import de.kirchrath.andy.target.data.repository.TargetRepository;
import de.kirchrath.andy.target.data.repository.TargetSyncRepository;
import de.kirchrath.andy.target.services.TargetSyncApplicationService;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

/** Notes to a Git repository (a local bare repository): the files, their updates and the failures. */
@SpringBootTest
@Import(TestcontainersConfig.class)
class TargetNoteIntegrationTest {

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private TenantEncryption encryption;

    @Autowired
    private TargetRepository targetRepository;

    @Autowired
    private TargetSyncRepository syncRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private TargetSyncApplicationService service;

    @MockitoBean
    private Push push;

    @TempDir
    private Path directory;

    private UUID tenantId;
    private final String owner = UUID.randomUUID().toString();

    @BeforeEach
    void setUp() {
        tenantId = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
    }

    private Path bare() throws Exception {
        var bare = directory.resolve("bare.git");
        Git.init().setBare(true).setInitialBranch("master").setDirectory(bare.toFile()).call().close();
        return bare;
    }

    private Target target(String url) {
        return context.callInTenant(tenantId, () -> targetRepository.save(Target.builder().owner(owner)
                .type(TargetType.MARKDOWN_GIT).kind(TargetKind.NOTE).name("Notes").url(url).username("me")
                .password(encryption.encrypt("token")).build()));
    }

    private String file(Path bare, String name) throws Exception {
        var check = directory.resolve("check-" + System.nanoTime());
        try (var git = Git.cloneRepository().setURI(bare.toUri().toString()).setDirectory(check.toFile()).call()) {
            return Files.exists(check.resolve(name)) ? Files.readString(check.resolve(name)) : null;
        }
    }

    private TargetSync sync(Target target, UUID id) {
        return context.callInTenant(tenantId, () -> syncRepository.findByTargetIdAndElementId(target.id(), id)).orElseThrow();
    }

    private void run(Runnable action) {
        context.runInTenant(tenantId, action);
    }

    @Test
    void thatANoteShouldBecomeAFileWhichKeepsItsNameWhenTheTitleChanges() throws Exception {
        // given
        var bare = bare();
        var target = target(bare.toUri().toString());
        var id = UUID.randomUUID();
        var name = "Ideas-" + id.toString().substring(0, 8) + ".md";

        // when
        run(() -> service.collect(Events.note(id, 1, owner, "Ideas", false)));
        run(service::send);
        run(() -> service.collect(Events.note(id, 2, owner, "Better ideas", true)));
        run(service::send);

        // then
        assertThat(file(bare, name)).contains("# Better ideas", "status: archived", "andy-version: 2",
                "[Open in Andy](https://andy.internal/t/" + tenantId + "/notes/" + id + ")");
        assertThat(sync(target, id)).extracting(TargetSync::status, TargetSync::transferred, TargetSync::externalId)
                .containsExactly(TargetSyncStatus.DONE, true, name);
    }

    @Test
    void thatANoteWhoseFileWasDeletedInTheRepositoryShouldBeGoneAndNotWrittenAgain() throws Exception {
        // given
        var bare = bare();
        var target = target(bare.toUri().toString());
        var id = UUID.randomUUID();
        var name = "Ideas-" + id.toString().substring(0, 8) + ".md";
        run(() -> service.collect(Events.note(id, 1, owner, "Ideas", false)));
        run(service::send);
        var work = directory.resolve("work");
        try (var git = Git.cloneRepository().setURI(bare.toUri().toString()).setDirectory(work.toFile()).call()) {
            Files.delete(work.resolve(name));
            git.add().setUpdate(true).addFilepattern(".").call();
            git.commit().setMessage("delete").setAuthor("a", "a@a.test").setCommitter("a", "a@a.test").setSign(false).call();
            git.push().setRemote("origin").add("refs/heads/master").call();
        }

        // when
        run(() -> service.collect(Events.note(id, 2, owner, "Ideas 2", false)));
        run(service::send);
        run(() -> service.collect(Events.note(id, 3, owner, "Ideas 3", false)));
        run(service::send);

        // then
        assertThat(sync(target, id).status()).isEqualTo(TargetSyncStatus.GONE);
        assertThat(file(bare, name)).isNull();
    }

    @Test
    void thatSeveralNotesShouldShareOneCommitAndAFailureShouldKeepThemForTheNextRun() throws Exception {
        // given
        var target = target(directory.resolve("missing.git").toUri().toString());
        var first = UUID.randomUUID();
        var second = UUID.randomUUID();
        run(() -> service.collect(Events.note(first, 1, owner, "A", false)));
        run(() -> service.collect(Events.note(second, 1, owner, "B", false)));

        // when
        run(service::send);

        // then
        assertThat(sync(target, first)).extracting(TargetSync::status, TargetSync::attempts)
                .containsExactly(TargetSyncStatus.FAILED, 1);
        assertThat(sync(target, second).status()).isEqualTo(TargetSyncStatus.FAILED);
        assertThat(context.callInTenant(tenantId, () -> targetRepository.findById(target.id())).orElseThrow().paused()).isFalse();
    }

    @Test
    void thatARefusedTokenShouldPauseTheTargetAndNotifyTheOwner() throws IOException {
        // given
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            exchange.getResponseHeaders().add("WWW-Authenticate", "Basic realm=\"git\"");
            exchange.sendResponseHeaders(401, -1);
            exchange.close();
        });
        server.start();
        try {
            var target = target("http://127.0.0.1:" + server.getAddress().getPort() + "/r.git");
            var first = UUID.randomUUID();
            var second = UUID.randomUUID();
            run(() -> service.collect(Events.note(first, 1, owner, "A", false)));
            run(() -> service.collect(Events.note(second, 1, owner, "B", false)));

            // when
            run(service::send);

            // then
            assertThat(context.callInTenant(tenantId, () -> targetRepository.findById(target.id())).orElseThrow().paused()).isTrue();
            assertThat(context.callInTenant(tenantId, () -> notificationRepository.findAll())).singleElement()
                    .satisfies(notification -> assertThat(notification.kind()).isEqualTo(NotificationKind.TARGET_RECONNECT));
        } finally {
            server.stop(0);
        }
    }
}
