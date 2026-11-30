package de.kirchrath.andy.alert.inbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import de.kirchrath.andy.alert.config.TestcontainersConfig;
import de.kirchrath.andy.alert.data.entity.Alert;
import de.kirchrath.andy.alert.data.entity.AlertTag;
import de.kirchrath.andy.alert.data.entity.OriginSource;
import de.kirchrath.andy.alert.data.entity.ProjectProjection;
import de.kirchrath.andy.alert.data.entity.ProjectStatus;
import de.kirchrath.andy.alert.data.entity.AlertSeverity;
import de.kirchrath.andy.alert.data.entity.AlertSource;
import de.kirchrath.andy.alert.data.entity.AlertStatus;
import de.kirchrath.andy.alert.data.entity.LifeArea;
import de.kirchrath.andy.alert.data.repository.AlertRepository;
import de.kirchrath.andy.alert.data.repository.AlertTagRepository;
import de.kirchrath.andy.alert.data.repository.ProjectProjectionRepository;
import de.kirchrath.andy.alert.data.repository.CoreAlertProjectionRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class AlertControllerTest {

    private static final OffsetDateTime EARLIER = OffsetDateTime.parse("2026-11-26T10:00:00+01:00");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AlertRepository alertRepository;

    @Autowired
    private AlertTagRepository alertTagRepository;

    @Autowired
    private JdbcAggregateTemplate aggregateTemplate;

    @Autowired
    private CoreAlertProjectionRepository projectionRepository;

    @Autowired
    private ProjectProjectionRepository projectProjectionRepository;

    @BeforeEach
    void setUp() {
        projectProjectionRepository.deleteAll();
        alertTagRepository.deleteAll();
        alertRepository.deleteAll();
        projectionRepository.deleteAll();
    }

    @Test
    void thatListingAlertsShouldResultIntoTheMostSevereFirstAndThenTheNewest() throws Exception {
        // given
        var info = save("Backup done", AlertSeverity.INFO, 2, AlertStatus.OPEN);
        var olderCritical = save("Disk almost full", AlertSeverity.CRITICAL, 0, AlertStatus.OPEN);
        var warning = save("Mail undeliverable", AlertSeverity.WARNING, 1, AlertStatus.ACKNOWLEDGED);
        var newerCritical = save("Disk full", AlertSeverity.CRITICAL, 0, AlertStatus.RESOLVED);

        // when / then
        mockMvc.perform(get("/alerts").param("page", "0").param("size", "10").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(newerCritical.id().toString(),
                        olderCritical.id().toString(), warning.id().toString(), info.id().toString())))
                .andExpect(jsonPath("$.items[0].title").value("Disk full"))
                .andExpect(jsonPath("$.items[0].area").value("PERSONAL"))
                .andExpect(jsonPath("$.items[0].severity").value("CRITICAL"))
                .andExpect(jsonPath("$.items[0].status").value("RESOLVED"))
                .andExpect(jsonPath("$.items[0].affectedSystem").value("nas01"))
                .andExpect(jsonPath("$.items[0].createdDate").isNotEmpty())
                .andExpect(jsonPath("$.totalCount").value(4));
    }

    @Test
    void thatListingAlertsByStatusesShouldResultIntoTheMatchingAlertsOnly() throws Exception {
        // given
        var open = save("Disk almost full", AlertSeverity.CRITICAL, 0, AlertStatus.OPEN);
        var acknowledged = save("Mail undeliverable", AlertSeverity.WARNING, 1, AlertStatus.ACKNOWLEDGED);
        save("Disk full", AlertSeverity.CRITICAL, 0, AlertStatus.RESOLVED);

        // when / then
        mockMvc.perform(get("/alerts").param("status", "OPEN", "ACKNOWLEDGED").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(open.id().toString(), acknowledged.id().toString())))
                .andExpect(jsonPath("$.totalCount").value(2));
    }

    @Test
    void thatListingAlertsByAreaShouldResultIntoTheAlertsOfThisAreaOnly() throws Exception {
        // given
        save("Disk almost full", AlertSeverity.CRITICAL, 0, AlertStatus.OPEN, LifeArea.PERSONAL);
        var work = save("Build server down", AlertSeverity.CRITICAL, 0, AlertStatus.OPEN, LifeArea.WORK);

        // when / then
        mockMvc.perform(get("/alerts").param("area", "WORK").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(work.id().toString())))
                .andExpect(jsonPath("$.items[0].area").value("WORK"))
                .andExpect(jsonPath("$.totalCount").value(1));
    }

    @Test
    void thatListingAlertsByStatusesAndAreaShouldResultIntoTheAlertsMatchingBoth() throws Exception {
        // given
        save("Disk almost full", AlertSeverity.CRITICAL, 0, AlertStatus.OPEN, LifeArea.PERSONAL);
        save("Build server down", AlertSeverity.CRITICAL, 0, AlertStatus.RESOLVED, LifeArea.WORK);
        var openWork = save("VPN certificate expires", AlertSeverity.WARNING, 1, AlertStatus.OPEN, LifeArea.WORK);

        // when / then
        mockMvc.perform(get("/alerts").param("status", "OPEN").param("area", "WORK").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(openWork.id().toString())))
                .andExpect(jsonPath("$.totalCount").value(1));
    }

    @Test
    void thatListingAlertsOfSeveralAreasShouldResultIntoTheAlertsOfTheseAreas() throws Exception {
        // given
        save("Disk almost full", AlertSeverity.CRITICAL, 0, AlertStatus.OPEN, LifeArea.PERSONAL);
        save("Build server down", AlertSeverity.CRITICAL, 0, AlertStatus.OPEN, LifeArea.WORK);

        // when / then
        mockMvc.perform(get("/alerts").param("area", "PERSONAL", "WORK").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(2));
    }

    @Test
    void thatListingAlertsWithAnUnknownAreaShouldResultIntoABadRequest() throws Exception {
        // when / then
        mockMvc.perform(get("/alerts").param("area", "UNKNOWN").with(jwt())).andExpect(status().isBadRequest());
    }

    @Test
    void thatListingAlertsWithAnUnknownStatusShouldResultIntoABadRequest() throws Exception {
        // when / then
        mockMvc.perform(get("/alerts").param("status", "UNKNOWN").with(jwt())).andExpect(status().isBadRequest());
    }

    @Test
    void thatListingAlertsWithoutTokenShouldResultIntoUnauthorized() throws Exception {
        // when / then
        mockMvc.perform(get("/alerts")).andExpect(status().isUnauthorized());
    }

    @Test
    void thatGettingAnAlertShouldResultIntoItsDataAndAudit() throws Exception {
        // given
        var alert = save("Disk almost full", AlertSeverity.CRITICAL, 0, AlertStatus.OPEN);

        // when / then
        mockMvc.perform(get("/alerts/{id}", alert.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Disk almost full"))
                .andExpect(jsonPath("$.data.message").value("Volume 1 is 94 % full"))
                .andExpect(jsonPath("$.data.severity").value("CRITICAL"))
                .andExpect(jsonPath("$.data.affectedSystem").value("nas01"))
                .andExpect(jsonPath("$.data.status").value("OPEN"))
                .andExpect(jsonPath("$.data.acknowledgedDate").doesNotExist())
                .andExpect(jsonPath("$.data.source").value("CORE"))
                .andExpect(jsonPath("$.data.sourceId").value(alert.sourceId().toString()))
                .andExpect(jsonPath("$.data.area").value("PERSONAL"))
                .andExpect(jsonPath("$.data.severityRank").doesNotExist())
                .andExpect(jsonPath("$.audit.version").value(0));
    }

    @Test
    void thatGettingAnUnknownAlertShouldResultIntoNotFound() throws Exception {
        // when / then
        mockMvc.perform(get("/alerts/{id}", UUID.randomUUID()).with(jwt())).andExpect(status().isNotFound());
    }

    @Test
    void thatAcknowledgingAnOpenAlertShouldResultIntoAnAcknowledgedAlertWithDate() throws Exception {
        // given
        var alert = save("Disk almost full", AlertSeverity.CRITICAL, 0, AlertStatus.OPEN);

        // when / then
        mockMvc.perform(post("/alerts/{id}/acknowledge", alert.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACKNOWLEDGED"))
                .andExpect(jsonPath("$.data.acknowledgedDate").isNotEmpty())
                .andExpect(jsonPath("$.audit.version").value(1));
    }

    @Test
    void thatAcknowledgingAnAcknowledgedAlertShouldResultIntoAnUnchangedAlert() throws Exception {
        // given
        var alert = save("Mail undeliverable", AlertSeverity.WARNING, 1, AlertStatus.ACKNOWLEDGED);

        // when / then
        mockMvc.perform(post("/alerts/{id}/acknowledge", alert.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.audit.version").value(0));
    }

    @Test
    void thatAcknowledgingAResolvedAlertShouldResultIntoAConflict() throws Exception {
        // given
        var alert = save("Disk full", AlertSeverity.CRITICAL, 0, AlertStatus.RESOLVED);

        // when / then
        mockMvc.perform(post("/alerts/{id}/acknowledge", alert.id()).with(jwt())).andExpect(status().isConflict());
    }

    @Test
    void thatResolvingAnAcknowledgedAlertShouldResultIntoAResolvedAlertWithDate() throws Exception {
        // given
        var alert = save("Mail undeliverable", AlertSeverity.WARNING, 1, AlertStatus.ACKNOWLEDGED);

        // when / then
        mockMvc.perform(post("/alerts/{id}/resolve", alert.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RESOLVED"))
                .andExpect(jsonPath("$.data.resolvedDate").isNotEmpty())
                .andExpect(jsonPath("$.audit.version").value(1));
    }

    @Test
    void thatResolvingAResolvedAlertShouldResultIntoAnUnchangedAlert() throws Exception {
        // given
        var alert = save("Disk full", AlertSeverity.CRITICAL, 0, AlertStatus.RESOLVED);

        // when / then
        mockMvc.perform(post("/alerts/{id}/resolve", alert.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.audit.version").value(0));
    }

    @Test
    void thatReopeningAResolvedAlertShouldResultIntoAnOpenAlertWithoutDates() throws Exception {
        // given
        var alert = alertRepository.save(save("Disk full", AlertSeverity.CRITICAL, 0, AlertStatus.RESOLVED)
                .toBuilder().acknowledgedDate(EARLIER).resolvedDate(EARLIER).build());

        // when / then
        mockMvc.perform(post("/alerts/{id}/reopen", alert.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("OPEN"))
                .andExpect(jsonPath("$.data.acknowledgedDate").doesNotExist())
                .andExpect(jsonPath("$.data.resolvedDate").doesNotExist())
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(jsonPath("$.audit.version").value(2));
    }

    @Test
    void thatReopeningAnOpenAlertShouldResultIntoAnUnchangedAlert() throws Exception {
        // given
        var alert = save("Disk almost full", AlertSeverity.CRITICAL, 0, AlertStatus.OPEN);

        // when / then
        mockMvc.perform(post("/alerts/{id}/reopen", alert.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.audit.version").value(0));
    }

    private Alert save(String title, AlertSeverity severity, int severityRank, AlertStatus status) {
        return save(title, severity, severityRank, status, LifeArea.PERSONAL);
    }

    private Alert save(String title, AlertSeverity severity, int severityRank, AlertStatus status, LifeArea area) {
        return alertRepository.save(Alert.builder()
                .source(AlertSource.CORE)
                .sourceId(UUID.randomUUID())
                .area(area)
                .title(title)
                .message("Volume 1 is 94 % full")
                .severity(severity)
                .severityRank(severityRank)
                .affectedSystem("nas01")
                .status(status)
                .build());
    }

    @Test
    void thatListingAlertsByProjectShouldResultIntoTheAlertsOfThisProjectOnly() throws Exception {
        // given
        var projectId = UUID.randomUUID();
        var open = saveInProject(LifeArea.PERSONAL, projectId, AlertStatus.OPEN);
        var resolved = saveInProject(LifeArea.PERSONAL, projectId, AlertStatus.RESOLVED);
        saveInProject(LifeArea.PERSONAL, UUID.randomUUID(), AlertStatus.OPEN);
        saveInProject(LifeArea.PERSONAL, null, AlertStatus.OPEN);

        // when / then
        mockMvc.perform(get("/alerts").param("project", projectId.toString()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id")
                        .value(containsInAnyOrder(open.id().toString(), resolved.id().toString())))
                .andExpect(jsonPath("$.items[0].projectId").value(projectId.toString()))
                .andExpect(jsonPath("$.totalCount").value(2));
        mockMvc.perform(get("/alerts").param("project", projectId.toString()).param("status", "OPEN").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(open.id().toString())));
    }

    @Test
    void thatSettingAnActiveProjectOfTheAreaShouldResultIntoAnAlertWithThatProject() throws Exception {
        // given
        var alert = saveInProject(LifeArea.PERSONAL, null, AlertStatus.OPEN);
        var projectId = project(LifeArea.PERSONAL, ProjectStatus.ACTIVE);

        // when / then
        mockMvc.perform(updateProject(alert, projectId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.projectId").value(projectId.toString()))
                .andExpect(jsonPath("$.audit.version").value(1));
        assertThat(alertRepository.findById(alert.id())).get().extracting(Alert::projectId).isEqualTo(projectId);
    }

    @Test
    void thatSettingAnUnknownOrForeignOrInactiveProjectShouldResultIntoABadRequest() throws Exception {
        // given
        var alert = saveInProject(LifeArea.PERSONAL, null, AlertStatus.OPEN);
        var projects = List.of(
                UUID.randomUUID(),
                project(LifeArea.WORK, ProjectStatus.ACTIVE),
                project(LifeArea.PERSONAL, ProjectStatus.ARCHIVED),
                project(LifeArea.PERSONAL, ProjectStatus.PROPOSED));

        // when / then
        for (var projectId : projects) {
            mockMvc.perform(updateProject(alert, projectId)).andExpect(status().isBadRequest());
        }
        assertThat(alertRepository.findById(alert.id())).get().extracting(Alert::projectId).isNull();
    }

    @Test
    void thatSettingTheSameArchivedProjectAgainKeepsItAndNoProjectIdRemovesIt() throws Exception {
        // given
        var projectId = project(LifeArea.PERSONAL, ProjectStatus.ARCHIVED);
        var alert = saveInProject(LifeArea.PERSONAL, projectId, AlertStatus.OPEN);

        // when / then
        mockMvc.perform(updateProject(alert, projectId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.projectId").value(projectId.toString()));
        mockMvc.perform(updateProject(alert, null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.projectId").doesNotExist());
    }

    @Test
    void thatSettingTheProjectOfAnUnknownAlertShouldResultIntoNotFound() throws Exception {
        // when / then
        mockMvc.perform(put("/alerts/{id}/project", UUID.randomUUID()).with(jwt())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isNotFound());
    }

    private MockHttpServletRequestBuilder updateProject(Alert alert, UUID projectId) {
        var body = projectId == null ? "{}" : "{\"projectId\": \"" + projectId + "\"}";
        return put("/alerts/{id}/project", alert.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    private UUID project(LifeArea area, ProjectStatus status) {
        var projectId = UUID.randomUUID();
        projectProjectionRepository.save(new ProjectProjection(null, projectId, 0, area, status));
        return projectId;
    }

    private Alert saveInProject(LifeArea area, UUID projectId, AlertStatus status) {
        return alertRepository.save(Alert.builder()
                .source(AlertSource.CORE)
                .sourceId(UUID.randomUUID())
                .area(area)
                .projectId(projectId)
                .status(status)
                .title("Disk almost full")
                .message("Volume 1 is 94 % full")
                .severity(AlertSeverity.CRITICAL)
                .severityRank(0)
                .affectedSystem("nas01")
                .build());
    }

    @Test
    void thatGettingAlertWithOriginShouldResultIntoItsOrigin() throws Exception {
        // given
        var saved = saveInProject(LifeArea.PERSONAL, null, AlertStatus.OPEN);
        var withOrigin = alertRepository.save(saved.toBuilder()
                .originSource(OriginSource.MAIL)
                .originFrom("Power company <billing@power.test>")
                .originSubject("Invoice 4711")
                .build());
        var withoutOrigin = saveInProject(LifeArea.PERSONAL, null, AlertStatus.OPEN);

        // when / then
        mockMvc.perform(get("/alerts/{id}", withOrigin.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.origin.source").value("MAIL"))
                .andExpect(jsonPath("$.data.origin.from").value("Power company <billing@power.test>"))
                .andExpect(jsonPath("$.data.origin.subject").value("Invoice 4711"));
        mockMvc.perform(get("/alerts/{id}", withoutOrigin.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.origin").doesNotExist());
    }

    @Test
    void thatARequestForwardedByTraefikFromTheOwnHttpsOriginShouldResultIntoNoCorsRejection() throws Exception {
        // given
        // Behind Traefik the service is called via http, while the browser sends its https origin.
        var request = post("/alerts/{id}/acknowledge", UUID.randomUUID())
                .with(jwt())
                .header(HttpHeaders.ORIGIN, "https://andy.internal")
                .header("X-Forwarded-Proto", "https")
                .header("X-Forwarded-Host", "andy.internal");

        // when
        var result = mockMvc.perform(request);

        // then
        result.andExpect(status().isNotFound());
    }

    @Test
    void thatListingAlertsByTagShouldResultIntoTheAlertsWithThisTagOnly() throws Exception {
        // given
        var tagged = save("Tagged", AlertSeverity.INFO, 2, AlertStatus.OPEN);
        tag(tagged, "tax", "home");
        var other = save("Tagged", AlertSeverity.INFO, 2, AlertStatus.OPEN);
        tag(other, "home");
        save("Tagged", AlertSeverity.INFO, 2, AlertStatus.OPEN);

        // when / then
        mockMvc.perform(get("/alerts").param("tag", " #Tax ").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(tagged.id().toString())))
                .andExpect(jsonPath("$.items[0].tags").value(contains("home", "tax")))
                .andExpect(jsonPath("$.totalCount").value(1));
        mockMvc.perform(get("/alerts").param("tag", "home").with(jwt()))
                .andExpect(jsonPath("$.totalCount").value(2));
    }

    @Test
    void thatListingAlertsByAnUnknownTagShouldResultIntoAnEmptyList() throws Exception {
        // given
        tag(save("Tagged", AlertSeverity.INFO, 2, AlertStatus.OPEN), "tax");

        // when / then
        mockMvc.perform(get("/alerts").param("tag", "unknown").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.totalPages").value(0))
                .andExpect(jsonPath("$.totalCount").value(0));
        mockMvc.perform(get("/alerts").param("tag", "###").with(jwt()))
                .andExpect(jsonPath("$.totalCount").value(0));
    }

    @Test
    void thatListingAlertsWithoutTagsShouldResultIntoEmptyTagLists() throws Exception {
        // given
        save("Tagged", AlertSeverity.INFO, 2, AlertStatus.OPEN);

        // when / then
        mockMvc.perform(get("/alerts").with(jwt()))
                .andExpect(jsonPath("$.items[0].tags").isEmpty())
                .andExpect(content().string(not(containsString(":null"))));
    }

    @Test
    void thatListingTheTagsShouldResultIntoTheSortedTagsOfTheShownAreas() throws Exception {
        // given
        tag(save("Personal", AlertSeverity.INFO, 2, AlertStatus.OPEN, LifeArea.PERSONAL), "home", "garden");
        tag(save("Work", AlertSeverity.INFO, 2, AlertStatus.OPEN, LifeArea.WORK), "tax", "home");

        // when / then
        mockMvc.perform(get("/alerts/tags").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(contains("garden", "home", "tax")));
        mockMvc.perform(get("/alerts/tags").param("area", "WORK").with(jwt()))
                .andExpect(jsonPath("$").value(contains("home", "tax")));
    }

    @Test
    void thatUpdatingTheTagsOfAnAlertShouldResultIntoTheNormalizedTagsWithoutAnEditedFlag() throws Exception {
        // given
        var alert = save("Tagged", AlertSeverity.INFO, 2, AlertStatus.OPEN);
        tag(alert, "old");

        // when / then
        mockMvc.perform(put("/alerts/{id}/tags", alert.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tags\": [\" #Tax \", \"TAX\", \"Home Office\", \"\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tags").value(contains("home office", "tax")));
        assertThat(alertTagRepository.findByAlertId(alert.id())).extracting(tag -> tag.tag())
                .containsExactlyInAnyOrder("tax", "home office");
        mockMvc.perform(put("/alerts/{id}/tags", alert.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(jsonPath("$.data.tags").isEmpty());
        assertThat(alertTagRepository.findByAlertId(alert.id())).isEmpty();
    }

    @Test
    void thatUpdatingTheTagsOfAnUnknownAlertShouldResultIntoNotFound() throws Exception {
        // when / then
        mockMvc.perform(put("/alerts/{id}/tags", java.util.UUID.randomUUID()).with(jwt())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void thatChangingTheStatusOfAlertShouldKeepItsTags() throws Exception {
        // given
        var alert = save("Tagged", AlertSeverity.INFO, 2, AlertStatus.OPEN);
        tag(alert, "tax");

        // when / then
        mockMvc.perform(post("/alerts/{id}/acknowledge", alert.id()).with(jwt()))
                .andExpect(jsonPath("$.data.tags").value(contains("tax")));
        mockMvc.perform(get("/alerts/{id}", alert.id()).with(jwt()))
                .andExpect(jsonPath("$.data.tags").value(contains("tax")));
    }

    private void tag(Alert alert, String... tags) {
        for (var tag : tags) {
            aggregateTemplate.insert(new AlertTag(null, alert.id(), tag));
        }
    }
}
