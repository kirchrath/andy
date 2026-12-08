package de.kirchrath.andy.source;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.platform.api.ElementTypes;
import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.api.Push;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.api.TenantEncryption;
import de.kirchrath.andy.source.api.SourceInputEventDto;
import de.kirchrath.andy.source.data.entity.Source;
import de.kirchrath.andy.source.data.entity.SourceType;
import de.kirchrath.andy.source.data.repository.SourceCursorRepository;
import de.kirchrath.andy.source.data.repository.SourceRepository;
import de.kirchrath.andy.source.services.SourcePollApplicationService;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

/** A Git repository (local, made with JGit): new and changed Markdown files become inputs once, nothing else does. */
@SpringBootTest
@Import(TestcontainersConfig.class)
class SourceMarkdownIntegrationTest {

    @TempDir
    private Path directory;

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private TenantEncryption encryption;

    @Autowired
    private SourceRepository sourceRepository;

    @Autowired
    private SourceCursorRepository cursorRepository;

    @Autowired
    private SourcePollApplicationService pollService;

    @MockitoBean
    private EventPublisher eventPublisher;

    @MockitoBean
    private Push push;

    @MockitoBean
    private ElementTypes elementTypes;

    private UUID tenantId;
    private final String owner = UUID.randomUUID().toString();
    private Git git;

    @BeforeEach
    void setUp() throws GitAPIException {
        tenantId = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
        when(elementTypes.isEnabled(any())).thenReturn(true);
        clearInvocations(eventPublisher, push);
        git = Git.init().setInitialBranch("main").setDirectory(directory.toFile()).call();
    }

    @Test
    void thatNewAndChangedMarkdownFilesShouldResultIntoInputsOnlyOnce() throws Exception {
        // given
        write("todo.md", "Buy milk\n");
        write("notes/idea.md", "An idea\n");
        write("readme.txt", "no markdown");
        write("empty.md", "  \n");
        write("big.md", "x".repeat(1_000_001));
        commit("first");
        var source = source();

        // when
        poll();

        // then
        assertThat(inputs()).extracting(SourceInputEventDto::subject, SourceInputEventDto::text)
                .containsExactlyInAnyOrder(org.assertj.core.groups.Tuple.tuple("todo.md", "Buy milk"),
                        org.assertj.core.groups.Tuple.tuple("notes/idea.md", "An idea"));
        assertThat(inputs()).allSatisfy(input -> {
            assertThat(input.sourceId()).isEqualTo(source.id());
            assertThat(input.from()).isNull();
            assertThat(input.triggeredBy()).isEqualTo(owner);
        });
        var head = context.callInTenant(tenantId, () -> cursorRepository.findBySourceId(source.id())).orElseThrow();
        assertThat(head.syncToken()).isEqualTo(git.getRepository().resolve("HEAD").name());

        // when nothing changed
        clearInvocations(eventPublisher);
        poll();

        // then
        assertThat(inputs()).isEmpty();

        // when one file changes, one is added and one only moves to a new commit without changing
        write("todo.md", "Buy milk and eggs\n");
        write("new.md", "New\n");
        commit("second");
        poll();

        // then
        assertThat(inputs()).extracting(SourceInputEventDto::subject, SourceInputEventDto::text)
                .containsExactlyInAnyOrder(org.assertj.core.groups.Tuple.tuple("todo.md", "Buy milk and eggs"),
                        org.assertj.core.groups.Tuple.tuple("new.md", "New"));

        // when a file is removed and another commit changes nothing readable
        clearInvocations(eventPublisher);
        Files.delete(directory.resolve("new.md"));
        write("readme.txt", "still no markdown");
        commit("third");
        poll();

        // then
        assertThat(inputs()).isEmpty();
    }

    @Test
    void thatAFileWithBrokenTextShouldCountAsFailure() throws Exception {
        // given
        Files.write(directory.resolve("broken.md"), new byte[] {(byte) 0xff, (byte) 0xfe, 'a'});
        commit("first");
        var source = source();

        // when
        poll();

        // then
        assertThat(inputs()).isEmpty();
        assertThat(context.callInTenant(tenantId, () -> cursorRepository.findBySourceId(source.id())).orElseThrow()
                .failures()).isEqualTo(1);
    }

    private Source source() {
        return context.callInTenant(tenantId, () -> sourceRepository.save(Source.builder()
                .owner(owner)
                .type(SourceType.MARKDOWN_GIT)
                .name("Notes")
                .url(directory.toUri().toString())
                .username("me")
                .password(encryption.encrypt("token"))
                .since(LocalDate.now())
                .build()));
    }

    private void write(String name, String text) throws IOException {
        var file = directory.resolve(name);
        Files.createDirectories(file.getParent());
        Files.writeString(file, text);
    }

    private void commit(String message) throws GitAPIException {
        git.add().addFilepattern(".").call();
        git.commit().setMessage(message).setAuthor("a", "a@a.test").setCommitter("a", "a@a.test").setSign(false).call();
    }

    private void poll() {
        context.runInTenant(tenantId, pollService::poll);
    }

    private List<SourceInputEventDto> inputs() {
        var captor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher, atLeast(0)).publish(eq("andy_source_input"), any(), captor.capture());
        return captor.getAllValues().stream().map(SourceInputEventDto.class::cast).toList();
    }
}
