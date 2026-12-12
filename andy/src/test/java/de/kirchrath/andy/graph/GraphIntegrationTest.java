package de.kirchrath.andy.graph;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.kafka.autoconfigure.KafkaConnectionDetails;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import de.kirchrath.andy.KafkaTestSender;
import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.graph.data.repository.GraphNodeRepository;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class GraphIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static final String AUDIT = """
            "audit": {"createdDate": "%s", "lastModifiedDate": "2026-03-01T10:00:00Z", "createdBy": "x", "lastModifiedBy": "x",
             "version": %d}""";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private KafkaConnectionDetails kafkaConnectionDetails;

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private GraphNodeRepository nodeRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private UUID tenantId;

    @BeforeEach
    void createTenant() {
        tenantId = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
    }

    private void send(String topic, UUID id, String data, int version) {
        send(topic, id, data, version, "2026-03-01T10:00:00Z");
    }

    private void send(String topic, UUID id, String data, int version, String created) {
        var json = "{\"id\": \"%s\", %s, \"data\": %s}".formatted(id, AUDIT.formatted(created, version), data);
        KafkaTestSender.send(kafkaConnectionDetails, topic, id, json, tenantId);
    }

    private static String task(String title, String status, String due, UUID project, String tags) {
        return """
                {"title": "%s", "priority": "NORMAL", "status": "%s", "source": "MANUAL", "edited": false, "tags": [%s]%s%s}"""
                .formatted(title, status, tags, due == null ? "" : ", \"dueDate\": \"" + due + "\"",
                        project == null ? "" : ", \"projectId\": \"" + project + "\"");
    }

    private static String project(String name, String status) {
        return "{\"name\": \"%s\", \"status\": \"%s\"}".formatted(name, status);
    }

    private static String note(String status, UUID project) {
        return "{\"title\": \"Idea\", \"summary\": \"s\", \"status\": \"%s\", \"source\": \"MANUAL\", \"edited\": false, \"tags\": []%s}"
                .formatted(status, project == null ? "" : ", \"projectId\": \"" + project + "\"");
    }

    private static String appointment(String start, String end, boolean allDay, String status) {
        return "{\"title\": \"Dentist\", \"start\": \"%s\", %s\"allDay\": %s, \"status\": \"%s\", \"source\": \"MANUAL\", \"edited\": false, \"tags\": []}"
                .formatted(start, end == null ? "" : "\"end\": \"" + end + "\", ", allDay, status);
    }

    private static String contract(String next, String status, boolean deleted) {
        return "{\"title\": \"Internet\", \"cancellationDateSetByMember\": false, \"leadWeeks\": 4, \"status\": \"%s\", \"edited\": false, \"deleted\": %s%s}"
                .formatted(status, deleted, next == null ? "" : ", \"nextCancellationDate\": \"" + next + "\"");
    }

    private static String invoice(UUID contract, String due, String invoiceDate, String status, boolean deleted) {
        return "{\"sender\": \"Telekom\", \"status\": \"%s\", \"edited\": false, \"deleted\": %s%s%s%s}".formatted(status, deleted,
                contract == null ? "" : ", \"contractId\": \"" + contract + "\"", due == null ? "" : ", \"dueDate\": \"" + due + "\"",
                invoiceDate == null ? "" : ", \"invoiceDate\": \"" + invoiceDate + "\"");
    }

    private MockHttpServletRequestBuilder member(MockHttpServletRequestBuilder request) {
        return request.with(jwt().jwt(token -> token.subject(UUID.randomUUID().toString())
                .claim("andy_tenants", List.of(Map.of("id", tenantId.toString(), "role", "MEMBER")))));
    }

    private JsonNode graph(String query) throws Exception {
        var body = mockMvc.perform(member(get("/t/{tenantId}/graph" + query, tenantId))).andExpect(status().isOk())
                .andExpect(content().string(not(containsString(":null")))).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body);
    }

    private long nodes() {
        return context.callInTenant(tenantId, nodeRepository::count);
    }

    private void awaitNodes(long count) {
        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(nodes()).isEqualTo(count));
    }

    private static List<String> labels(JsonNode graph, String kind) {
        return graph.get("nodes").valueStream().filter(node -> kind.equals(node.get("kind").asString()))
                .map(node -> node.get("label").asString()).sorted().toList();
    }

    @Test
    void thatEveryElementShouldBecomeANodeWithEdgesToItsProjectTagsAndDay() throws Exception {
        // given
        var project = UUID.randomUUID();
        var task = UUID.randomUUID();
        var contract = UUID.randomUUID();

        // when
        send("andy_project_project", project, project("Move", "ACTIVE"), 0);
        send("andy_task_task", task, task("Pack", "OPEN", "2026-04-02T10:00:00Z", project, "\"home\", \"home\""), 0);
        send("andy_note_note", UUID.randomUUID(), note("ACTIVE", project), 0);
        send("andy_appointment_appointment", UUID.randomUUID(), appointment("2099-01-01T09:00:00Z", null, false, "SCHEDULED"), 0);
        send("andy_contract_contract", contract, contract("2099-05-01", "ACTIVE", false), 0);
        send("andy_invoice_invoice", UUID.randomUUID(), invoice(contract, "2099-06-01", "2099-05-20", "OPEN", false), 0);
        send("andy_invoice_invoice", UUID.randomUUID(), invoice(null, null, "2099-07-07", "OPEN", false), 0);

        // then
        awaitNodes(14);
        var graph = graph("");
        assertThat(labels(graph, "TASK")).containsExactly("Pack");
        assertThat(labels(graph, "TAG")).containsExactly("home");
        assertThat(labels(graph, "PROJECT")).containsExactly("Move");
        assertThat(labels(graph, "CONTRACT")).containsExactly("Internet");
        assertThat(labels(graph, "INVOICE")).containsExactly("Telekom", "Telekom");
        assertThat(labels(graph, "DAY")).contains("2026-04-02", "2099-06-01", "2099-07-07");
        var kinds = graph.get("edges").valueStream().map(edge -> edge.get("kind").asString()).toList();
        assertThat(kinds).contains("IN_PROJECT", "HAS_TAG", "ON_DAY", "OF_CONTRACT");
        assertThat(graph.get("truncated").asBoolean()).isFalse();
    }

    @Test
    void thatFiltersShouldNarrowTheGraphToKindsProjectTagAndPeriod() throws Exception {
        // given
        var project = UUID.randomUUID();
        send("andy_project_project", project, project("Move", "ACTIVE"), 0);
        send("andy_task_task", UUID.randomUUID(), task("In project", "OPEN", "2026-04-02T10:00:00Z", project, "\"a\""), 0);
        send("andy_task_task", UUID.randomUUID(), task("Other", "OPEN", "2026-08-02T10:00:00Z", null, "\"a\", \"b\""), 0);
        send("andy_task_task", UUID.randomUUID(), task("Undated", "OPEN", null, null, ""), 0);
        send("andy_task_task", UUID.randomUUID(), task("Finished", "DONE", null, null, ""), 0);
        send("andy_note_note", UUID.randomUUID(), note("ACTIVE", null), 0);
        awaitNodes(11);

        // then
        assertThat(labels(graph("?kind=TASK"), "TASK")).containsExactly("In project", "Other", "Undated");
        assertThat(labels(graph("?kind=TASK&all=true"), "TASK")).contains("Finished");
        assertThat(labels(graph("?kind=NOTE"), "TASK")).isEmpty();
        assertThat(labels(graph("?kind=TASK&project=" + project), "TASK")).containsExactly("In project");
        assertThat(labels(graph("?kind=TASK&tag=b"), "TASK")).containsExactly("Other");
        assertThat(labels(graph("?kind=TASK&tag=a&project=" + project), "TASK")).containsExactly("In project");
        assertThat(labels(graph("?kind=TASK&tag=b&project=" + project), "TASK")).isEmpty();
        assertThat(labels(graph("?kind=TASK&tag=nobody"), "TASK")).isEmpty();
        assertThat(labels(graph("?kind=TASK&from=2026-06-01"), "TASK")).containsExactly("Other", "Undated");
        assertThat(labels(graph("?kind=TASK&to=2026-06-01"), "TASK")).containsExactly("In project", "Undated");
        assertThat(graph("?kind=NOTE&kind=PROJECT").get("nodes")).hasSize(2);
        assertThat(graph("?kind=TAG").get("nodes")).isEmpty();
        mockMvc.perform(member(get("/t/{tenantId}/graph?limit=5", tenantId))).andExpect(status().isBadRequest());
    }

    @Test
    void thatTheLimitShouldTruncateTheGraphAndReportHowManyElementsMatch() throws Exception {
        // given
        for (var i = 0; i < 3; i++) {
            send("andy_task_task", UUID.randomUUID(), task("Task " + i, "OPEN", null, null, ""), 0);
        }
        awaitNodes(3);

        // when
        var graph = graph("?limit=100");

        // then
        assertThat(graph.get("matchingElements").asLong()).isEqualTo(3);
        assertThat(graph.get("shownElements").asLong()).isEqualTo(3);
    }

    @Test
    void thatOnlyNewerVersionsShouldChangeTheGraphAndRemovedElementsAndUnusedHubsShouldDisappear() throws Exception {
        // given
        var task = UUID.randomUUID();
        var contract = UUID.randomUUID();
        var invoice = UUID.randomUUID();
        var project = UUID.randomUUID();
        send("andy_task_task", task, task("Old", "OPEN", "2026-04-02T10:00:00Z", null, "\"x\""), 1);
        awaitNodes(3);

        // when
        send("andy_task_task", task, task("Stale", "OPEN", null, null, ""), 1);
        send("andy_task_task", task, task("New", "OPEN", "2026-04-03T10:00:00Z", null, "\"y\""), 2);
        send("andy_contract_contract", contract, contract(null, "ACTIVE", false), 0);
        send("andy_invoice_invoice", invoice, invoice(contract, "2099-06-01", null, "OPEN", false), 0);
        send("andy_project_project", project, project("Idea", "PROPOSED"), 0);

        // then
        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(labels(graph("?kind=TASK"), "TASK")).containsExactly("New"));
        await().atMost(TIMEOUT).untilAsserted(() -> {
            var changed = graph("");
            assertThat(labels(changed, "TAG")).containsExactly("y");
            assertThat(labels(changed, "DAY")).contains("2026-04-03", "2099-06-01").doesNotContain("2026-04-02");
        });

        // when
        send("andy_task_task", task, task("Gone", "DONE", null, null, ""), 3);
        send("andy_contract_contract", contract, contract(null, "ACTIVE", true), 1);
        send("andy_invoice_invoice", invoice, invoice(contract, "2099-06-01", null, "OPEN", true), 1);
        send("andy_project_project", project, project("Idea", "REJECTED"), 1);

        // then
        await().atMost(TIMEOUT).untilAsserted(() -> {
            assertThat(labels(graph("?all=true"), "CONTRACT")).isEmpty();
            assertThat(labels(graph("?all=true"), "INVOICE")).isEmpty();
            assertThat(labels(graph("?all=true"), "PROJECT")).isEmpty();
        });
        assertThat(labels(graph("?all=true"), "TASK")).containsExactly("Gone");
    }

    @Test
    void thatAppointmentsShouldCountUntilTheirEndAndNotesAndAppointmentsBeCancelledOrArchivedOnlyWithAll() throws Exception {
        // given
        send("andy_appointment_appointment", UUID.randomUUID(), appointment("2020-01-01T09:00:00Z", null, false, "SCHEDULED"), 0);
        send("andy_appointment_appointment", UUID.randomUUID(), appointment("2020-01-01T00:00:00Z", null, true, "SCHEDULED"), 0);
        send("andy_appointment_appointment", UUID.randomUUID(), appointment("2020-01-01T09:00:00Z", "2099-01-01T09:00:00Z", false, "SCHEDULED"), 0);
        send("andy_appointment_appointment", UUID.randomUUID(), appointment("2099-01-01T09:00:00Z", null, false, "CANCELLED"), 0);
        send("andy_note_note", UUID.randomUUID(), note("ARCHIVED", null), 0);
        send("andy_contract_contract", UUID.randomUUID(), contract(null, "ENDED", false), 0);
        awaitNodes(9);

        // then
        assertThat(labels(graph("?kind=CONTRACT"), "CONTRACT")).isEmpty();
        assertThat(labels(graph("?kind=CONTRACT&all=true"), "CONTRACT")).hasSize(1);
        assertThat(labels(graph("?kind=APPOINTMENT"), "APPOINTMENT")).hasSize(1);
        assertThat(labels(graph("?kind=APPOINTMENT&all=true"), "APPOINTMENT")).hasSize(4);
        assertThat(labels(graph("?kind=NOTE"), "NOTE")).isEmpty();
        assertThat(labels(graph("?kind=NOTE&all=true"), "NOTE")).hasSize(1);
    }

    @Test
    void thatAGraphThatDoesNotFitTheLimitShouldStopBeforeTheElementThatNoLongerFitsAndBeMarkedTruncated() throws Exception {
        // given
        for (var i = 0; i < 55; i++) {
            send("andy_task_task", UUID.randomUUID(), task("Task " + i, "OPEN", null, null, "\"tag" + i + "\""), 0);
        }
        awaitNodes(110);

        // when
        var graph = graph("?limit=100");

        // then
        assertThat(graph.get("nodes")).hasSize(100);
        assertThat(graph.get("truncated").asBoolean()).isTrue();
        assertThat(graph.get("matchingElements").asLong()).isEqualTo(55);
        assertThat(graph.get("shownElements").asLong()).isEqualTo(50);
    }
}
