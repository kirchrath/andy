package de.kirchrath.andy.appointment.inbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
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
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import de.kirchrath.andy.appointment.config.TestcontainersConfig;
import de.kirchrath.andy.appointment.data.entity.Appointment;
import de.kirchrath.andy.appointment.data.entity.AppointmentTag;
import de.kirchrath.andy.appointment.data.entity.OriginSource;
import de.kirchrath.andy.appointment.data.repository.ProjectProjectionRepository;
import de.kirchrath.andy.appointment.data.entity.ProjectStatus;
import de.kirchrath.andy.appointment.data.entity.ProjectProjection;
import de.kirchrath.andy.appointment.data.entity.AppointmentSource;
import de.kirchrath.andy.appointment.data.entity.AppointmentStatus;
import de.kirchrath.andy.appointment.data.entity.LifeArea;
import de.kirchrath.andy.appointment.data.repository.AppointmentRepository;
import de.kirchrath.andy.appointment.data.repository.AppointmentTagRepository;
import de.kirchrath.andy.appointment.data.repository.CoreAppointmentProjectionRepository;
import de.kirchrath.andy.appointment.services.TimeProvider;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class AppointmentControllerTest {

    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-11-26T12:00:00+01:00");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AppointmentRepository appointmentRepository;

    @Autowired
    private AppointmentTagRepository appointmentTagRepository;

    @Autowired
    private JdbcAggregateTemplate aggregateTemplate;

    @Autowired
    private CoreAppointmentProjectionRepository projectionRepository;

    @MockitoSpyBean
    private TimeProvider timeProvider;

    private Appointment yesterday;
    private Appointment running;
    private Appointment tomorrow;
    private Appointment nextWeek;

    @Autowired
    private ProjectProjectionRepository projectProjectionRepository;

    @BeforeEach
    void setUp() {
        projectProjectionRepository.deleteAll();
        appointmentTagRepository.deleteAll();
        appointmentRepository.deleteAll();
        projectionRepository.deleteAll();
        when(timeProvider.now()).thenReturn(NOW);
        yesterday = save("Dentist", "2026-11-25T10:00:00+01:00", "2026-11-25T11:00:00+01:00");
        running = save("Conference", "2026-11-26T09:00:00+01:00", "2026-11-26T17:00:00+01:00");
        tomorrow = save("Bridge day", "2026-11-27T00:00:00+01:00", null);
        nextWeek = save("Tyre change", "2026-12-03T09:00:00+01:00", null);
    }

    @Test
    void thatListingUpcomingAppointmentsShouldResultIntoRunningAndFutureAppointmentsEarliestFirst() throws Exception {
        // when / then
        mockMvc.perform(get("/appointments").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(
                        running.id().toString(), tomorrow.id().toString(), nextWeek.id().toString())))
                .andExpect(jsonPath("$.items[0].title").value("Conference"))
                .andExpect(jsonPath("$.items[0].area").value("PERSONAL"))
                .andExpect(jsonPath("$.items[0].end").isNotEmpty())
                .andExpect(jsonPath("$.items[0].allDay").value(false))
                .andExpect(jsonPath("$.items[0].location").value("Town hall"))
                .andExpect(jsonPath("$.items[0].status").value("SCHEDULED"))
                .andExpect(jsonPath("$.items[0].edited").value(false))
                .andExpect(jsonPath("$.items[2].end").doesNotExist())
                .andExpect(jsonPath("$.totalCount").value(3));
    }

    @Test
    void thatListingPastAppointmentsShouldResultIntoFinishedAppointmentsLatestFirst() throws Exception {
        // when / then
        mockMvc.perform(get("/appointments").param("period", "PAST").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(yesterday.id().toString())));
    }

    @Test
    void thatListingAllAppointmentsShouldResultIntoAllAppointmentsEarliestFirst() throws Exception {
        // when / then
        mockMvc.perform(get("/appointments").param("period", "ALL").param("page", "0").param("size", "2").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(yesterday.id().toString(), running.id().toString())))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.totalCount").value(4));
    }

    @Test
    void thatListingAppointmentsInARangeShouldResultIntoTheOverlappingAppointments() throws Exception {
        // given
        var allDayTomorrow = appointmentRepository.save(tomorrow.toBuilder()
                .allDay(true)
                .effectiveEnd(OffsetDateTime.parse("2026-11-28T00:00:00+01:00"))
                .build());

        // when / then
        mockMvc.perform(get("/appointments/range")
                        .param("from", "2026-11-26T12:00:00+01:00")
                        .param("to", "2026-11-28T00:00:00+01:00")
                        .with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(running.id().toString(), allDayTomorrow.id().toString())))
                .andExpect(jsonPath("$.items[1].allDay").value(true))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.totalCount").value(2));
    }

    @Test
    void thatListingUpcomingAppointmentsOfAnAreaShouldResultIntoTheAppointmentsOfThisAreaOnly() throws Exception {
        // given
        var work = appointmentRepository.save(nextWeek.toBuilder().area(LifeArea.WORK).build());

        // when / then
        mockMvc.perform(get("/appointments").param("area", "WORK").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(work.id().toString())))
                .andExpect(jsonPath("$.items[0].area").value("WORK"))
                .andExpect(jsonPath("$.totalCount").value(1));
    }

    @Test
    void thatListingPastAppointmentsOfAnAreaShouldResultIntoNoAppointmentsOfOtherAreas() throws Exception {
        // when / then
        mockMvc.perform(get("/appointments").param("period", "PAST").param("area", "WORK").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty());
    }

    @Test
    void thatListingAllAppointmentsOfAnAreaShouldResultIntoTheAppointmentsOfThisAreaOnly() throws Exception {
        // when / then
        mockMvc.perform(get("/appointments").param("period", "ALL").param("area", "PERSONAL").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(4));
    }

    @Test
    void thatListingAppointmentsInARangeOfAnAreaShouldResultIntoTheOverlappingAppointmentsOfThisArea()
            throws Exception {
        // given
        var work = appointmentRepository.save(running.toBuilder().area(LifeArea.WORK).build());

        // when / then
        mockMvc.perform(get("/appointments/range")
                        .param("from", "2026-11-26T12:00:00+01:00")
                        .param("to", "2026-11-28T00:00:00+01:00")
                        .param("area", "WORK")
                        .with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(work.id().toString())))
                .andExpect(jsonPath("$.totalCount").value(1));
    }

    @Test
    void thatListingAllAppointmentsOfSeveralAreasShouldResultIntoTheAppointmentsOfTheseAreas() throws Exception {
        // given
        appointmentRepository.save(nextWeek.toBuilder().area(LifeArea.WORK).build());

        // when / then
        mockMvc.perform(get("/appointments").param("period", "ALL").param("area", "PERSONAL", "WORK").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(4));
    }

    @Test
    void thatListingAppointmentsWithAnUnknownAreaShouldResultIntoABadRequest() throws Exception {
        // when / then
        mockMvc.perform(get("/appointments").param("area", "UNKNOWN").with(jwt())).andExpect(status().isBadRequest());
    }

    @Test
    void thatListingAppointmentsInARangeWithoutEndShouldResultIntoABadRequest() throws Exception {
        // when / then
        mockMvc.perform(get("/appointments/range").param("from", "2026-11-26T12:00:00+01:00").with(jwt()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void thatListingAppointmentsWithoutTokenShouldResultIntoUnauthorized() throws Exception {
        // when / then
        mockMvc.perform(get("/appointments")).andExpect(status().isUnauthorized());
    }

    @Test
    void thatGettingAnAppointmentShouldResultIntoItsDataAndAudit() throws Exception {
        // when / then
        mockMvc.perform(get("/appointments/{id}", running.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Conference"))
                .andExpect(jsonPath("$.data.allDay").value(false))
                .andExpect(jsonPath("$.data.location").value("Town hall"))
                .andExpect(jsonPath("$.data.description").value("Bring the badge"))
                .andExpect(jsonPath("$.data.status").value("SCHEDULED"))
                .andExpect(jsonPath("$.data.cancelledDate").doesNotExist())
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(jsonPath("$.data.effectiveEnd").doesNotExist())
                .andExpect(jsonPath("$.data.source").value("CORE"))
                .andExpect(jsonPath("$.data.area").value("PERSONAL"))
                .andExpect(jsonPath("$.data.edited").value(false))
                .andExpect(jsonPath("$.audit.version").value(0));
    }

    @Test
    void thatGettingAnUnknownAppointmentShouldResultIntoNotFound() throws Exception {
        // when / then
        mockMvc.perform(get("/appointments/{id}", UUID.randomUUID()).with(jwt())).andExpect(status().isNotFound());
    }

    @Test
    void thatUpdatingAnAppointmentToAllDayShouldResultIntoAnEditedAppointmentOverUntilTheEndOfItsLastDay()
            throws Exception {
        // when / then
        mockMvc.perform(put("/appointments/{id}", nextWeek.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Holiday", "start": "2026-12-03T00:00:00+01:00",
                                 "end": "2026-12-05T00:00:00+01:00", "allDay": true, "version": 0}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Holiday"))
                .andExpect(jsonPath("$.data.allDay").value(true))
                .andExpect(jsonPath("$.data.location").doesNotExist())
                .andExpect(jsonPath("$.data.edited").value(true))
                .andExpect(jsonPath("$.audit.version").value(1));
        assertThat(appointmentRepository.findById(nextWeek.id())).get()
                .extracting(Appointment::effectiveEnd)
                .satisfies(end -> assertThat(end.toInstant())
                        .isEqualTo(OffsetDateTime.parse("2026-12-06T00:00:00+01:00").toInstant()));
    }

    @Test
    void thatUpdatingAnAppointmentWithAnotherAreaShouldResultIntoTheUnchangedArea() throws Exception {
        // when / then
        mockMvc.perform(put("/appointments/{id}", nextWeek.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Tyre change", "start": "2026-12-03T09:00:00+01:00", "allDay": false,
                                 "area": "WORK", "version": 0}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.area").value("PERSONAL"));
        assertThat(appointmentRepository.findById(nextWeek.id())).get()
                .extracting(Appointment::area)
                .isEqualTo(LifeArea.PERSONAL);
    }

    @Test
    void thatUpdatingAnAppointmentWithoutEndShouldResultIntoAnAppointmentOverAtItsStart() throws Exception {
        // when / then
        mockMvc.perform(put("/appointments/{id}", nextWeek.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Tyre change", "start": "2026-12-04T09:00:00+01:00", "allDay": false,
                                 "location": "Garage Lenz", "version": 0}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.end").doesNotExist())
                .andExpect(jsonPath("$.data.location").value("Garage Lenz"));
        assertThat(appointmentRepository.findById(nextWeek.id())).get()
                .extracting(Appointment::effectiveEnd)
                .satisfies(end -> assertThat(end.toInstant())
                        .isEqualTo(OffsetDateTime.parse("2026-12-04T09:00:00+01:00").toInstant()));
    }

    @Test
    void thatUpdatingAnAppointmentWithEndBeforeStartShouldResultIntoABadRequest() throws Exception {
        // when / then
        mockMvc.perform(put("/appointments/{id}", nextWeek.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Tyre change", "start": "2026-12-03T09:00:00+01:00",
                                 "end": "2026-12-03T08:00:00+01:00", "allDay": false, "version": 0}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void thatUpdatingAnAppointmentInAnOutdatedVersionShouldResultIntoAConflict() throws Exception {
        // when / then
        mockMvc.perform(put("/appointments/{id}", nextWeek.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Tyre change", "start": "2026-12-03T09:00:00+01:00", "allDay": false,
                                 "version": 3}
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void thatCancellingAScheduledAppointmentShouldResultIntoACancelledAppointmentWithDate() throws Exception {
        // when / then
        mockMvc.perform(post("/appointments/{id}/cancel", tomorrow.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.cancelledDate").isNotEmpty())
                .andExpect(jsonPath("$.data.edited").value(true))
                .andExpect(jsonPath("$.audit.version").value(1));

        // when / then
        mockMvc.perform(post("/appointments/{id}/cancel", tomorrow.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.audit.version").value(1));
    }

    @Test
    void thatRestoringACancelledAppointmentShouldResultIntoAScheduledAppointmentWithoutDate() throws Exception {
        // given
        appointmentRepository.save(tomorrow.toBuilder().status(AppointmentStatus.CANCELLED).cancelledDate(NOW).build());

        // when / then
        mockMvc.perform(post("/appointments/{id}/restore", tomorrow.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SCHEDULED"))
                .andExpect(jsonPath("$.data.cancelledDate").doesNotExist())
                .andExpect(jsonPath("$.audit.version").value(2));

        // when / then
        mockMvc.perform(post("/appointments/{id}/restore", tomorrow.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.audit.version").value(2));
    }

    private Appointment save(String title, String start, String end) {
        var startTime = OffsetDateTime.parse(start);
        var endTime = end == null ? null : OffsetDateTime.parse(end);
        return appointmentRepository.save(Appointment.builder()
                .source(AppointmentSource.CORE)
                .sourceId(UUID.randomUUID())
                .area(LifeArea.PERSONAL)
                .title(title)
                .start(startTime)
                .end(endTime)
                .location("Town hall")
                .description("Bring the badge")
                .effectiveEnd(endTime == null ? startTime : endTime)
                .status(AppointmentStatus.SCHEDULED)
                .build());
    }

    @Test
    void thatListingAppointmentsByProjectShouldResultIntoAppointmentsOfThisProjectOnly() throws Exception {
        // given
        var projectId = UUID.randomUUID();
        var first = saveInProject(LifeArea.PERSONAL, projectId, AppointmentStatus.SCHEDULED);
        var second = saveInProject(LifeArea.PERSONAL, projectId, AppointmentStatus.CANCELLED);
        saveInProject(LifeArea.PERSONAL, UUID.randomUUID(), AppointmentStatus.SCHEDULED);
        saveInProject(LifeArea.PERSONAL, null, AppointmentStatus.SCHEDULED);

        // when / then
        for (var period : List.of("UPCOMING", "ALL")) {
            mockMvc.perform(get("/appointments").param("period", period).param("project", projectId.toString())
                            .with(jwt()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.items[*].id")
                            .value(containsInAnyOrder(first.id().toString(), second.id().toString())))
                    .andExpect(jsonPath("$.items[0].projectId").value(projectId.toString()))
                    .andExpect(jsonPath("$.totalCount").value(2));
        }
        mockMvc.perform(get("/appointments").param("period", "PAST").param("project", projectId.toString())
                        .with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(0));
        mockMvc.perform(get("/appointments/range").param("from", "2026-12-01T00:00:00+01:00")
                        .param("to", "2026-12-31T00:00:00+01:00").param("project", projectId.toString()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id")
                        .value(containsInAnyOrder(first.id().toString(), second.id().toString())));
    }

    @Test
    void thatUpdatingaAppointmentWithAnActiveProjectOfTheAreaShouldResultIntoThatProject() throws Exception {
        // given
        var appointment = saveInProject(LifeArea.PERSONAL, null, AppointmentStatus.SCHEDULED);
        var projectId = project(LifeArea.PERSONAL, ProjectStatus.ACTIVE);

        // when / then
        mockMvc.perform(update(appointment, projectId, 0))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.projectId").value(projectId.toString()))
                .andExpect(jsonPath("$.data.edited").value(true));
        assertThat(appointmentRepository.findById(appointment.id())).get().extracting(Appointment::projectId).isEqualTo(projectId);
    }

    @Test
    void thatUpdatingaAppointmentWithAnUnknownOrForeignOrInactiveProjectShouldResultIntoABadRequest() throws Exception {
        // given
        var appointment = saveInProject(LifeArea.PERSONAL, null, AppointmentStatus.SCHEDULED);
        var projects = List.of(
                UUID.randomUUID(),
                project(LifeArea.WORK, ProjectStatus.ACTIVE),
                project(LifeArea.PERSONAL, ProjectStatus.ARCHIVED),
                project(LifeArea.PERSONAL, ProjectStatus.PROPOSED));

        // when / then
        for (var projectId : projects) {
            mockMvc.perform(update(appointment, projectId, 0)).andExpect(status().isBadRequest());
        }
        assertThat(appointmentRepository.findById(appointment.id())).get().extracting(Appointment::projectId).isNull();
    }

    @Test
    void thatUpdatingaAppointmentKeepsItsProjectEvenIfArchivedAndWithoutProjectIdRemovesIt() throws Exception {
        // given
        var projectId = project(LifeArea.PERSONAL, ProjectStatus.ARCHIVED);
        var appointment = saveInProject(LifeArea.PERSONAL, projectId, AppointmentStatus.SCHEDULED);

        // when / then
        mockMvc.perform(update(appointment, projectId, 0))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.projectId").value(projectId.toString()));
        mockMvc.perform(update(appointment, null, 1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.projectId").doesNotExist());
    }

    private MockHttpServletRequestBuilder update(Appointment appointment, UUID projectId, long version) {
        var project = projectId == null ? "" : ", \"projectId\": \"" + projectId + "\"";
        return put("/appointments/{id}", appointment.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\": \"Dentist\", \"start\": \"2026-12-03T09:00:00+01:00\", \"allDay\": false, \"version\": " + version + project + "}");
    }

    private UUID project(LifeArea area, ProjectStatus status) {
        var projectId = UUID.randomUUID();
        projectProjectionRepository.save(new ProjectProjection(null, projectId, 0, area, status));
        return projectId;
    }

    private Appointment saveInProject(LifeArea area, UUID projectId, AppointmentStatus status) {
        return appointmentRepository.save(Appointment.builder()
                .source(AppointmentSource.CORE)
                .sourceId(UUID.randomUUID())
                .area(area)
                .projectId(projectId)
                .status(status)
                .title("Dentist")
                .start(java.time.OffsetDateTime.parse("2026-12-03T09:00:00+01:00"))
                .effectiveEnd(java.time.OffsetDateTime.parse("2026-12-03T09:00:00+01:00"))
                .edited(false)
                .build());
    }

    @Test
    void thatGettingAppointmentWithOriginShouldResultIntoItsOrigin() throws Exception {
        // given
        var saved = saveInProject(LifeArea.PERSONAL, null, AppointmentStatus.SCHEDULED);
        var withOrigin = appointmentRepository.save(saved.toBuilder()
                .originSource(OriginSource.MAIL)
                .originFrom("Power company <billing@power.test>")
                .originSubject("Invoice 4711")
                .build());
        var withoutOrigin = saveInProject(LifeArea.PERSONAL, null, AppointmentStatus.SCHEDULED);

        // when / then
        mockMvc.perform(get("/appointments/{id}", withOrigin.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.origin.source").value("MAIL"))
                .andExpect(jsonPath("$.data.origin.from").value("Power company <billing@power.test>"))
                .andExpect(jsonPath("$.data.origin.subject").value("Invoice 4711"));
        mockMvc.perform(get("/appointments/{id}", withoutOrigin.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.origin").doesNotExist());
    }

    @Test
    void thatARequestForwardedByTraefikFromTheOwnHttpsOriginShouldResultIntoNoCorsRejection() throws Exception {
        // given
        // Behind Traefik the service is called via http, while the browser sends its https origin.
        var request = post("/appointments/{id}/cancel", UUID.randomUUID())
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
    void thatListingAppointmentsByTagShouldResultIntoTheAppointmentsWithThisTagOnly() throws Exception {
        // given
        var tagged = save("Tagged", "2026-12-03T09:00:00+01:00", null);
        tag(tagged, "tax", "home");
        var other = save("Tagged", "2026-12-03T09:00:00+01:00", null);
        tag(other, "home");
        save("Tagged", "2026-12-03T09:00:00+01:00", null);

        // when / then
        mockMvc.perform(get("/appointments").param("tag", " #Tax ").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(tagged.id().toString())))
                .andExpect(jsonPath("$.items[0].tags").value(contains("home", "tax")))
                .andExpect(jsonPath("$.totalCount").value(1));
        mockMvc.perform(get("/appointments").param("tag", "home").with(jwt()))
                .andExpect(jsonPath("$.totalCount").value(2));
    }

    @Test
    void thatListingAppointmentsByAnUnknownTagShouldResultIntoAnEmptyList() throws Exception {
        // given
        tag(save("Tagged", "2026-12-03T09:00:00+01:00", null), "tax");

        // when / then
        mockMvc.perform(get("/appointments").param("tag", "unknown").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.totalPages").value(0))
                .andExpect(jsonPath("$.totalCount").value(0));
        mockMvc.perform(get("/appointments").param("tag", "###").with(jwt()))
                .andExpect(jsonPath("$.totalCount").value(0));
    }

    @Test
    void thatListingAppointmentsWithoutTagsShouldResultIntoEmptyTagLists() throws Exception {
        // given
        save("Tagged", "2026-12-03T09:00:00+01:00", null);

        // when / then
        mockMvc.perform(get("/appointments").with(jwt()))
                .andExpect(jsonPath("$.items[0].tags").isEmpty())
                .andExpect(content().string(not(containsString(":null"))));
    }

    @Test
    void thatListingTheTagsShouldResultIntoTheSortedTags() throws Exception {
        // given
        tag(save("Tagged", "2026-12-03T09:00:00+01:00", null), "home", "garden");
        tag(save("Tagged", "2026-12-03T09:00:00+01:00", null), "tax", "home");

        // when / then
        mockMvc.perform(get("/appointments/tags").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(contains("garden", "home", "tax")));
        mockMvc.perform(get("/appointments/tags").param("area", "WORK").with(jwt()))
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void thatUpdatingTheTagsOfAppointmentShouldResultIntoTheNormalizedTags() throws Exception {
        // given
        var appointment = save("Tagged", "2026-12-03T09:00:00+01:00", null);
        tag(appointment, "old");

        // when / then
        mockMvc.perform(put("/appointments/{id}", appointment.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON).content(
                        """
                        {"title": "Dentist", "start": "2026-12-03T09:00:00+01:00", "allDay": false, "version": 0, "tags": [" #Tax ", "TAX", "Home Office", ""]}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tags").value(contains("home office", "tax")));
        assertThat(appointmentTagRepository.findByAppointmentId(appointment.id())).extracting(tag -> tag.tag())
                .containsExactlyInAnyOrder("tax", "home office");
    }

    @Test
    void thatUpdatingAppointmentWithoutTagsShouldResultIntoNoTags() throws Exception {
        // given
        var appointment = save("Tagged", "2026-12-03T09:00:00+01:00", null);
        tag(appointment, "old");

        // when / then
        mockMvc.perform(put("/appointments/{id}", appointment.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON).content(
                        """
                        {"title": "Dentist", "start": "2026-12-03T09:00:00+01:00", "allDay": false, "version": 0}
                        """))
                .andExpect(jsonPath("$.data.tags").isEmpty());
        assertThat(appointmentTagRepository.findByAppointmentId(appointment.id())).isEmpty();
    }

    @Test
    void thatChangingTheStatusOfAppointmentShouldKeepItsTags() throws Exception {
        // given
        var appointment = save("Tagged", "2026-12-03T09:00:00+01:00", null);
        tag(appointment, "tax");

        // when / then
        mockMvc.perform(post("/appointments/{id}/cancel", appointment.id()).with(jwt()))
                .andExpect(jsonPath("$.data.tags").value(contains("tax")));
        mockMvc.perform(get("/appointments/{id}", appointment.id()).with(jwt()))
                .andExpect(jsonPath("$.data.tags").value(contains("tax")));
    }

    private void tag(Appointment appointment, String... tags) {
        for (var tag : tags) {
            aggregateTemplate.insert(new AppointmentTag(null, appointment.id(), tag));
        }
    }
}
