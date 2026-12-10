package de.kirchrath.andy.ask;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.ask.data.entity.AskItem;
import de.kirchrath.andy.ask.data.entity.AskKind;
import de.kirchrath.andy.ask.inbound.AskTools;
import de.kirchrath.andy.ask.services.AskApplicationService;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

/** The tools of a question read the items of the tenant of the question, whatever thread calls them. */
@SpringBootTest
@Import(TestcontainersConfig.class)
class AskToolsIntegrationTest {

    private static final ZoneId ZONE = ZoneId.of("Europe/Berlin");

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private AskApplicationService service;

    @Autowired
    private JdbcAggregateTemplate template;

    private UUID tenantId;
    private final UUID project = UUID.randomUUID();
    private final UUID dentist = UUID.randomUUID();
    private final UUID pack = UUID.randomUUID();

    @BeforeEach
    void fill() {
        tenantId = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
        context.runInTenant(tenantId, () -> {
            insert(project, AskKind.PROJECT, "Move", "to Hamburg", true, null, null, List.of());
            insert(pack, AskKind.TASK, "Pack boxes", "kitchen first", true, "2026-04-02T10:00:00+02:00", project, List.of("home"));
            insert(UUID.randomUUID(), AskKind.TASK, "Call bank", "", false, "2026-03-01T10:00:00+01:00", null, List.of());
            insert(dentist, AskKind.APPOINTMENT, "Dentist", "Dr. Smith", true, "2026-04-03T09:00:00+02:00", null, List.of("health"));
            insert(UUID.randomUUID(), AskKind.NOTE, "Idea", "x".repeat(700), true, null, null, List.of());
        });
    }

    private void insert(UUID id, AskKind kind, String title, String body, boolean active, String at, UUID projectId, List<String> tags) {
        template.insert(new AskItem(id, kind, title, body, active ? "OPEN" : "DONE", active, at == null ? null : OffsetDateTime.parse(at),
                null, projectId, tags, 0, OffsetDateTime.now()));
    }

    private AskTools tools(int calls, int results) {
        return new AskTools(tenantId, context, service, ZONE, calls, results);
    }

    @Test
    void thatASearchShouldFilterByWordsKindStatePeriodTagAndProjectAndRememberTheHitsAsSources() {
        // given
        var tools = tools(20, 20);

        // when / then
        assertThat(tools.search("boxes kitchen", null, null, null, null, null, null)).startsWith("Hits: 1").contains("Pack boxes");
        assertThat(tools.search(null, "task", true, null, null, null, null)).startsWith("Hits: 1").contains("Pack boxes");
        assertThat(tools.search(null, "TASK,APPOINTMENT", null, "2026-04-02", "2026-04-02", null, null)).startsWith("Hits: 1")
                .contains("Pack boxes").doesNotContain("Dentist");
        assertThat(tools.search(null, null, null, null, null, "HEALTH", null)).contains("Dentist").doesNotContain("Pack");
        assertThat(tools.search(null, null, null, null, null, null, project.toString())).startsWith("Hits: 1").contains("Pack boxes");
        assertThat(tools.sources()).containsExactlyInAnyOrder(pack, dentist);
    }

    @Test
    void thatTheResultsShouldBeLimitedAndCountedAndALongTextShortened() {
        // given
        var tools = tools(20, 2);

        // when
        var found = tools.search(null, null, null, null, null, null, null);

        // then
        assertThat(found).startsWith("Hits: 5 (the first 2 are shown)");
        assertThat(found.lines().count()).isEqualTo(3);
        assertThat(tools.count(null, "NOTE", null, null, null, null, null)).isEqualTo("Count: 1");
        assertThat(tools.search("xxx", null, null, null, null, null, null)).contains("...");
    }

    @Test
    void thatAnItemAndTheProjectsShouldBeReadAndAnUnknownOneNot() {
        // given
        var tools = tools(20, 20);

        // when / then
        assertThat(tools.item(dentist.toString())).contains("Dentist").contains("Dr. Smith");
        assertThat(tools.item(UUID.randomUUID().toString())).isEqualTo("There is no item with this id.");
        assertThat(tools.projects()).contains("Move");
        assertThat(tools.sources()).containsExactly(dentist);
    }

    @Test
    void thatInvalidParametersShouldResultIntoAnAnswerForTheAiAndTheCallLimitIntoAHint() {
        // given
        var tools = tools(3, 20);

        // when / then
        assertThat(tools.search(null, "SPACESHIP", null, null, null, null, null)).startsWith("Invalid parameter");
        assertThat(tools.search(null, null, null, "tomorrow", null, null, null)).startsWith("Invalid parameter");
        assertThat(tools.item("nonsense")).startsWith("Invalid parameter");
        assertThat(tools.projects()).contains("limit of 3 tool calls");
    }
}
