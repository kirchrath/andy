package de.kirchrath.andy.analysis;

import de.kirchrath.andy.analysis.dto.InputElementDto;
import de.kirchrath.andy.analysis.data.entity.InputElement;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.analysis.dto.AnalysisJobDto;
import de.kirchrath.andy.analysis.dto.ElementTypeDto;
import de.kirchrath.andy.analysis.dto.InputChangedDto;
import de.kirchrath.andy.analysis.services.InputAnalysisApplicationService;
import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.api.Push;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.api.TenantEncryption;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

@SpringBootTest
@Import(TestcontainersConfig.class)
@TestPropertySource(properties = {"app.analysis.max-queued=2", "app.analysis.max-attempts=4",
        "app.analysis.backoff-base=1m", "app.analysis.backoff-max=3m", "app.analysis.lease=10m"})
class InputAnalysisIntegrationTest {

    @Autowired
    private InputAnalysisApplicationService service;

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private TenantEncryption encryption;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private de.kirchrath.andy.analysis.data.repository.InputElementRepository elements;

    @MockitoBean
    private EventPublisher eventPublisher;

    @MockitoBean
    private Push push;

    private UUID tenantId;

    @BeforeEach
    void createTenant() {
        tenantId = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
        clearInvocations(eventPublisher, push);
    }

    @Test
    void thatATenantWithoutAiSettingShouldResultIntoWaitingInputs() {
        // given
        var id = insert("RECEIVED", 0, "now()", null);

        // when
        inTenant(service::plan);

        // then
        assertThat(status(id)).isEqualTo("RECEIVED");
        verifyNoInteractions(eventPublisher, push);
    }

    @Test
    void thatPlanningShouldResultIntoAtMostTwoQueuedInputsTheOldestFirstAndAJobForEach() {
        // given
        setting("sk-secret");
        var first = insert("RECEIVED", 0, "now() - interval '3 minutes'", null);
        var second = insert("RECEIVED", 0, "now() - interval '2 minutes'", null);
        var third = insert("RECEIVED", 0, "now() - interval '1 minutes'", null);
        var later = insert("RECEIVED", 0, "now() + interval '1 hour'", null);

        // when
        inTenant(service::plan);

        // then
        assertThat(status(first)).isEqualTo("QUEUED");
        assertThat(status(second)).isEqualTo("QUEUED");
        assertThat(status(third)).isEqualTo("RECEIVED");
        assertThat(status(later)).isEqualTo("RECEIVED");
        verify(eventPublisher).publish("andy_analysis_job", first, new AnalysisJobDto(first));
        verify(eventPublisher).publish("andy_analysis_job", second, new AnalysisJobDto(second));
        verify(push).toTenant("inputs", new InputChangedDto(first));

        // when
        clearInvocations(eventPublisher);
        inTenant(service::plan);

        // then
        assertThat(status(third)).isEqualTo("RECEIVED");
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void thatAnExpiredLeaseShouldResultIntoAFailedAttemptAndTheInputQueuedAgainAfterTheBackoff() {
        // given
        setting("sk-secret");
        var id = insert("QUEUED", 0, "now()", "now() - interval '11 minutes'");

        // when
        inTenant(service::plan);

        // then
        assertThat(status(id)).isEqualTo("RECEIVED");
        assertThat(attempts(id)).isEqualTo(1);
        assertThat(failure(id)).isEqualTo("No result within 10 minutes");
        assertThat(delayOf(id)).isBetween(Duration.ofSeconds(50), Duration.ofSeconds(70));
    }

    @Test
    void thatBeginningShouldResultIntoTheRequestWithTheDecryptedKeyOnlyForAQueuedInput() {
        // given
        setting("sk-secret");
        var queued = insert("QUEUED", 0, "now()", "now()");
        var received = insert("RECEIVED", 0, "now()", null);

        // when
        var request = inTenant(() -> service.begin(queued));

        // then
        assertThat(request).isNotNull();
        assertThat(request.apiKey()).isEqualTo("sk-secret");
        assertThat(request.types()).containsExactlyInAnyOrder(ElementTypeDto.values());
        assertThat(request.knownTags()).isEmpty();
        assertThat(request.text()).isEqualTo("text");
        assertThat(request.toString()).doesNotContain("sk-secret");
        assertThat(inTenant(() -> service.begin(received))).isNull();
        assertThat(inTenant(() -> service.begin(UUID.randomUUID()))).isNull();
    }

    @Test
    void thatBeginningShouldResultIntoTheOriginOfAnInputFromASourceAndNoneForAManualInput() {
        // given
        setting("sk-secret");
        var manual = insert("QUEUED", 0, "now()", "now()");
        var fromSource = insert("QUEUED", 0, "now()", "now()");
        var sourceId = UUID.randomUUID();
        context.callInTenant(tenantId, () -> jdbcClient.sql(
                "UPDATE input SET source_id = ?, origin_from = 'a@andy.test', origin_subject = 'Hi' WHERE id = ?")
                .param(sourceId).param(fromSource).update());

        // when / then
        assertThat(inTenant(() -> service.begin(manual)).origin()).isNull();
        assertThat(inTenant(() -> service.begin(fromSource)).origin())
                .isEqualTo(new de.kirchrath.andy.platform.api.ElementOriginDto(sourceId, "a@andy.test", "Hi"));
    }

    @Test
    void thatBeginningWithoutApiKeyShouldResultIntoARequestWithoutKey() {
        // given
        setting(null);
        var queued = insert("QUEUED", 0, "now()", "now()");

        // when / then
        assertThat(inTenant(() -> service.begin(queued)).apiKey()).isNull();
    }

    @Test
    void thatBeginningWithoutSettingShouldResultIntoAFailedAttempt() {
        // given
        var queued = insert("QUEUED", 0, "now()", "now()");

        // when
        var request = inTenant(() -> service.begin(queued));

        // then
        assertThat(request).isNull();
        assertThat(status(queued)).isEqualTo("RECEIVED");
        assertThat(failure(queued)).isEqualTo("The tenant has no AI setting");
    }

    @Test
    void thatBeginningWithAnAddressTheServerMayNotCallShouldResultIntoAFailedAttempt() {
        // given
        context.callInTenant(tenantId, () -> jdbcClient.sql("""
                INSERT INTO ai_setting (id, type, base_url, model, created_date, last_modified_date, created_by,
                    last_modified_by, version)
                VALUES (?, 'OLLAMA', 'http://localhost:11434', 'llama3', now(), now(), 'system', 'system', 0)""")
                .param(UUID.randomUUID()).update());
        var queued = insert("QUEUED", 0, "now()", "now()");

        // when
        var request = inTenant(() -> service.begin(queued));

        // then
        assertThat(request).isNull();
        assertThat(attempts(queued)).isEqualTo(1);
        assertThat(failure(queued)).isNotBlank();
    }

    @Test
    void thatSwitchedOffTypesShouldBeLeftOutAndAllTypesOffShouldResultIntoWaitingInputs() {
        // given
        setting("sk-secret");
        var waiting = insert("RECEIVED", 0, "now() - interval '1 minutes'", null);
        var queued = insert("QUEUED", 0, "now()", "now()");
        disable("TASK");

        // when / then
        assertThat(inTenant(() -> service.begin(queued)).types())
                .containsExactlyInAnyOrder(ElementTypeDto.APPOINTMENT, ElementTypeDto.NOTE, ElementTypeDto.SHOPPING,
                        ElementTypeDto.CONTRACT, ElementTypeDto.INVOICE);

        // given
        disable("APPOINTMENT");
        disable("NOTE");
        disable("SHOPPING");
        disable("CONTRACT");
        disable("INVOICE");
        clearInvocations(eventPublisher, push);

        // when
        inTenant(service::plan);
        var request = inTenant(() -> service.begin(queued));

        // then
        assertThat(status(waiting)).isEqualTo("RECEIVED");
        assertThat(request).isNull();
        assertThat(status(queued)).isEqualTo("RECEIVED");
        assertThat(attempts(queued)).isZero();
        verify(push).toTenant("inputs", new InputChangedDto(queued));
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void thatCompletingShouldResultIntoAnalyzedOnlyForAQueuedInput() {
        // given
        var queued = insert("QUEUED", 1, "now()", "now()");
        var failed = insert("FAILED", 4, "now()", null);
        clearInvocations(push);

        // when
        inTenant(() -> service.complete(queued, java.util.List.of()));
        inTenant(() -> service.complete(failed, java.util.List.of()));
        inTenant(() -> service.complete(UUID.randomUUID(), java.util.List.of()));

        // then
        assertThat(status(queued)).isEqualTo("ANALYZED");
        assertThat(status(failed)).isEqualTo("FAILED");
        verify(push).toTenant("inputs", new InputChangedDto(queued));
    }

    @Test
    void thatCompletingShouldKeepTheFoundElementsAndReplaceThoseOfAnEarlierAnalysis() {
        // given
        var input = insert("QUEUED", 1, "now()", "now()");
        var task = new InputElementDto(ElementTypeDto.TASK, UUID.randomUUID(), "Pack");
        var note = new InputElementDto(ElementTypeDto.NOTE, UUID.randomUUID(), "Trip");

        // when
        inTenant(() -> service.complete(input, java.util.List.of(task, note)));

        // then
        assertThat(inTenant(() -> elements.findByInputIdInOrderByPosition(java.util.List.of(input))))
                .extracting(InputElement::id, InputElement::title, InputElement::position)
                .containsExactly(org.assertj.core.groups.Tuple.tuple(task.id(), "Pack", 0), org.assertj.core.groups.Tuple.tuple(note.id(), "Trip", 1));

        // given
        context.callInTenant(tenantId, () -> jdbcClient.sql("UPDATE input SET status = 'QUEUED' WHERE id = ?").param(input).update());

        // when
        inTenant(() -> service.complete(input, java.util.List.of(task)));

        // then
        assertThat(inTenant(() -> elements.findByInputIdInOrderByPosition(java.util.List.of(input)))).hasSize(1);
    }

    @Test
    void thatFailingShouldResultIntoDoublingBackoffsUpToTheMaximumAndThenFailed() {
        // given
        var ids = new UUID[] {insert("QUEUED", 0, "now()", "now()"), insert("QUEUED", 1, "now()", "now()"),
                insert("QUEUED", 2, "now()", "now()"), insert("QUEUED", 3, "now()", "now()")};

        // when
        for (var id : ids) {
            inTenant(() -> service.fail(id, "x".repeat(600)));
        }
        inTenant(() -> service.fail(ids[0], "not queued any more"));

        // then
        assertThat(delayOf(ids[0])).isBetween(Duration.ofSeconds(50), Duration.ofSeconds(70));
        assertThat(delayOf(ids[1])).isBetween(Duration.ofSeconds(110), Duration.ofSeconds(130));
        assertThat(delayOf(ids[2])).isBetween(Duration.ofSeconds(170), Duration.ofSeconds(190));
        assertThat(status(ids[3])).isEqualTo("FAILED");
        assertThat(attempts(ids[3])).isEqualTo(4);
        assertThat(failure(ids[3])).hasSize(500);
        assertThat(attempts(ids[0])).isEqualTo(1);
    }

    @Test
    void thatPostponingShouldResultIntoAllDueInputsWaitingWithoutAFailedAttempt() {
        // given
        var queued = insert("QUEUED", 2, "now()", "now()");
        var due = insert("RECEIVED", 0, "now()", "null");
        var later = insert("RECEIVED", 1, "now() + interval '30 minutes'", "null");
        var analyzed = insert("ANALYZED", 0, "now()", "null");

        // when
        inTenant(() -> service.postpone(queued, false));
        inTenant(() -> service.postpone(analyzed, false));

        // then
        assertThat(status(queued)).isEqualTo("RECEIVED");
        assertThat(attempts(queued)).isEqualTo(2);
        assertThat(delayOf(queued)).isBetween(Duration.ofSeconds(50), Duration.ofSeconds(70));
        assertThat(delayOf(due)).isBetween(Duration.ofSeconds(50), Duration.ofSeconds(70));
        assertThat(delayOf(later)).isGreaterThan(Duration.ofMinutes(29));
        assertThat(waiting(queued)).isTrue();
        assertThat(waiting(due)).isTrue();
        assertThat(waiting(later)).isFalse();
        assertThat(status(analyzed)).isEqualTo("ANALYZED");
        verify(push, times(2)).toTenant(any(), any());
    }

    @Test
    void thatInputsThatWaitAlreadyShouldResultIntoNoFurtherSignalAndNoWaitingOnceTheAiAnswers() {
        // given
        var first = insert("QUEUED", 0, "now()", "now()");
        var second = insert("RECEIVED", 0, "now()", "null");
        var third = insert("QUEUED", 0, "now()", "now()");
        inTenant(() -> service.postpone(first, false));
        clearInvocations(push);

        // when
        inTenant(() -> service.postpone(third, false));

        // then
        verify(push, times(1)).toTenant(any(), any());

        // when
        requeue(first);
        clearInvocations(push);
        inTenant(() -> service.postpone(first, false));

        // then
        verify(push, times(1)).toTenant(any(), any());
        assertThat(status(first)).isEqualTo("RECEIVED");

        // when
        requeue(first);
        requeue(second);
        inTenant(() -> service.complete(first, java.util.List.of()));
        inTenant(() -> service.fail(second, "Broken"));

        // then
        assertThat(waiting(first)).isFalse();
        assertThat(waiting(second)).isFalse();
        assertThat(waiting(third)).isTrue();
    }

    @Test
    void thatAnUnknownAddressShouldResultIntoTheReasonAtTheWaitingInputsUntilItIsKnown() {
        // given
        var queued = insert("QUEUED", 0, "now()", "now()");
        var due = insert("RECEIVED", 0, "now()", "null");
        inTenant(() -> service.postpone(queued, false));
        requeue(queued);
        clearInvocations(push);

        // when
        inTenant(() -> service.postpone(queued, true));

        // then
        assertThat(addressUnknown(queued)).isTrue();
        assertThat(addressUnknown(due)).isTrue();
        verify(push, times(2)).toTenant(any(), any());

        // when
        requeue(queued);
        inTenant(() -> service.postpone(queued, false));

        // then
        assertThat(addressUnknown(queued)).isFalse();
        assertThat(addressUnknown(due)).isFalse();
    }

    @Test
    void thatInputsThatWaitedForTheAiShouldResultIntoTheirAnalysisInTheOrderTheyWereGiven() {
        // given
        setting("sk-secret");
        var ids = java.util.stream.IntStream.range(0, 6).mapToObj(position -> {
            var id = insert("RECEIVED", 0, "now()", "null");
            jdbcUpdate("UPDATE input SET created_date = now() - make_interval(mins => ?) WHERE id = ?", 60 - position, id);
            return id;
        }).toList();
        jdbcUpdate("UPDATE input SET status = 'QUEUED', queued_at = now() WHERE id = ?", ids.getLast());
        inTenant(() -> service.postpone(ids.getLast(), false));
        ids.forEach(id -> jdbcUpdate("UPDATE input SET next_attempt_at = now() - interval '1 second' WHERE id = ?", id));

        // when
        inTenant(service::plan);

        // then
        var queued = ids.stream().filter(id -> "QUEUED".equals(status(id))).toList();
        assertThat(queued).isEqualTo(ids.subList(0, 2));
    }

    private void jdbcUpdate(String sql, Object... parameters) {
        context.callInTenant(tenantId, () -> jdbcClient.sql(sql).params(parameters).update());
    }

    private boolean addressUnknown(UUID id) {
        return context.callInTenant(tenantId, () -> jdbcClient.sql("SELECT ai_address_unknown FROM input WHERE id = ?")
                .param(id).query(Boolean.class).single());
    }

    private boolean waiting(UUID id) {
        return context.callInTenant(tenantId, () -> jdbcClient.sql("SELECT waiting_for_ai FROM input WHERE id = ?")
                .param(id).query(Boolean.class).single());
    }

    private void requeue(UUID id) {
        context.callInTenant(tenantId, () -> jdbcClient.sql("UPDATE input SET status = 'QUEUED', queued_at = now() WHERE id = ?")
                .param(id).update());
    }

    private void inTenant(Runnable action) {
        context.runInTenant(tenantId, action);
    }

    private <T> T inTenant(java.util.function.Supplier<T> action) {
        return context.callInTenant(tenantId, action);
    }

    private void setting(String apiKey) {
        context.callInTenant(tenantId, () -> jdbcClient.sql("""
                INSERT INTO ai_setting (id, type, model, api_key, created_date, last_modified_date, created_by,
                    last_modified_by, version)
                VALUES (?, 'ANTHROPIC', 'claude', ?, now(), now(), 'system', 'system', 0)""")
                .param(UUID.randomUUID()).param(apiKey == null ? null : encryption.encrypt(apiKey)).update());
    }

    private void disable(String type) {
        context.callInTenant(tenantId, () -> jdbcClient.sql("""
                INSERT INTO disabled_element_type (id, type, created_date, last_modified_date, created_by,
                    last_modified_by, version)
                VALUES (?, ?, now(), now(), 'system', 'system', 0)""")
                .param(UUID.randomUUID()).param(type).update());
    }

    @Test
    void thatBeginningShouldResultIntoTheActiveAndProposedProjectsOnlyForAnInputWithoutProject() {
        // given
        setting("sk-secret");
        var active = project("Moving", "ACTIVE");
        var proposed = project("Taxes", "PROPOSED");
        project("Old", "ARCHIVED");
        project("No", "REJECTED");
        var queued = insert("QUEUED", 0, "now()", "now()");
        var withProject = insert("QUEUED", 0, "now()", "now()");
        context.callInTenant(tenantId, () -> jdbcClient.sql("UPDATE input SET project_id = ? WHERE id = ?")
                .param(active).param(withProject).update());

        // when
        var request = inTenant(() -> service.begin(queued));
        var chosen = inTenant(() -> service.begin(withProject));

        // then
        assertThat(request.projectId()).isNull();
        assertThat(request.projects()).extracting(p -> p.id(), p -> p.name())
                .containsExactly(org.assertj.core.groups.Tuple.tuple(active, "Moving"),
                        org.assertj.core.groups.Tuple.tuple(proposed, "Taxes"));
        assertThat(chosen.projectId()).isEqualTo(active);
        assertThat(chosen.projects()).isEmpty();
    }

    private UUID project(String name, String status) {
        var id = UUID.randomUUID();
        context.callInTenant(tenantId, () -> jdbcClient.sql("""
                INSERT INTO project (id, name, name_key, status, created_date, last_modified_date, created_by,
                    last_modified_by, version)
                VALUES (?, ?, ?, ?, now(), now(), 'system', 'system', 0)""")
                .param(id).param(name).param(name.toLowerCase()).param(status).update());
        return id;
    }

    private UUID insert(String status, int attempts, String nextAttemptAt, String queuedAt) {
        var id = UUID.randomUUID();
        context.callInTenant(tenantId, () -> jdbcClient.sql("""
                INSERT INTO input (id, text, status, attempts, queued_at, next_attempt_at, created_date,
                    last_modified_date, created_by, last_modified_by, version)
                VALUES (?, 'text', ?, ?, %s, %s, now(), now(), 'system', 'system', 0)"""
                .formatted(queuedAt == null ? "NULL" : queuedAt, nextAttemptAt))
                .param(id).param(status).param(attempts).update());
        return id;
    }

    private String status(UUID id) {
        return query(id, "status", String.class);
    }

    private int attempts(UUID id) {
        return query(id, "attempts", Integer.class);
    }

    private String failure(UUID id) {
        return query(id, "failure", String.class);
    }

    private Duration delayOf(UUID id) {
        return Duration.between(OffsetDateTime.now(), query(id, "next_attempt_at", OffsetDateTime.class));
    }

    private <T> T query(UUID id, String column, Class<T> type) {
        return context.callInTenant(tenantId, () -> jdbcClient.sql("SELECT " + column + " FROM input WHERE id = ?")
                .param(id).query(type).single());
    }
}
