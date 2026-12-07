package de.kirchrath.andy.appointment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.appointment.api.AppointmentEventDto;
import de.kirchrath.andy.appointment.api.AppointmentSourceDto;
import de.kirchrath.andy.appointment.api.AppointmentStatusDto;
import de.kirchrath.andy.appointment.data.entity.Appointment;
import de.kirchrath.andy.appointment.data.entity.AppointmentSource;
import de.kirchrath.andy.appointment.data.entity.AppointmentStatus;
import de.kirchrath.andy.appointment.data.repository.AppointmentRepository;
import de.kirchrath.andy.appointment.dto.AppointmentChangedDto;
import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.api.Push;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class AppointmentIntegrationTest {

    private static final String TOPIC = "andy_appointment_appointment";
    private static final String PATH = "/t/{tenantId}/appointments";
    private static final OffsetDateTime NOW = OffsetDateTime.now(ZoneOffset.UTC);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private AppointmentRepository appointmentRepository;

    @Autowired
    private de.kirchrath.andy.appointment.services.AppointmentTags appointmentTags;

    @Autowired
    private org.springframework.transaction.support.TransactionTemplate transactionTemplate;

    @MockitoBean
    private EventPublisher eventPublisher;

    @MockitoBean
    private Push push;

    private UUID tenantId;
    private UUID userId;

    @BeforeEach
    void createTenant() {
        tenantId = UUID.randomUUID();
        userId = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
        clearInvocations(eventPublisher, push);
    }

    @Test
    void thatListingByPeriodShouldResultIntoUpcomingEarliestFirstPastLatestFirstAndAllWithPages() throws Exception {
        // given
        var past = save(appointment("Past", NOW.minusDays(3), null, false));
        var olderPast = save(appointment("Older", NOW.minusDays(5), NOW.minusDays(4), false));
        var running = save(appointment("Running", NOW.minusHours(1), NOW.plusHours(1), false));
        var later = save(appointment("Later", NOW.plusDays(1), null, false));

        // when / then
        mockMvc.perform(member(get(PATH, tenantId)))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(jsonPath("$.totalCount").value(2))
                .andExpect(jsonPath("$.items[0].id").value(running.id().toString()))
                .andExpect(jsonPath("$.items[0].status").value("SCHEDULED"))
                .andExpect(jsonPath("$.items[0].allDay").value(false))
                .andExpect(jsonPath("$.items[0].edited").value(false))
                .andExpect(jsonPath("$.items[1].id").value(later.id().toString()))
                .andExpect(jsonPath("$.items[1].end").doesNotExist())
                .andExpect(jsonPath("$.items[1].location").doesNotExist());
        mockMvc.perform(member(get(PATH, tenantId)).param("period", "PAST"))
                .andExpect(jsonPath("$.totalCount").value(2))
                .andExpect(jsonPath("$.items[0].id").value(past.id().toString()))
                .andExpect(jsonPath("$.items[1].id").value(olderPast.id().toString()));
        mockMvc.perform(member(get(PATH, tenantId)).param("period", "ALL").param("size", "3"))
                .andExpect(jsonPath("$.totalCount").value(4))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.items.length()").value(3))
                .andExpect(jsonPath("$.items[0].id").value(olderPast.id().toString()));
        mockMvc.perform(member(get(PATH, tenantId)).param("period", "SOMETIME")).andExpect(status().isBadRequest());
    }

    @Test
    void thatAnAllDayAppointmentShouldBeUpcomingUntilTheEndOfItsLastDay() throws Exception {
        // given
        var today = NOW.toLocalDate().atStartOfDay().atOffset(ZoneOffset.UTC);
        var allDay = save(appointment("Holiday", today, today, true));

        // when / then
        assertThat(allDay.effectiveEnd()).isEqualTo(today.plusDays(1));
        mockMvc.perform(member(get(PATH, tenantId)))
                .andExpect(jsonPath("$.items[0].id").value(allDay.id().toString()))
                .andExpect(jsonPath("$.items[0].allDay").value(true));
    }

    @Test
    void thatListingARangeShouldResultIntoTheAppointmentsThatOverlapItEarliestFirstInOnePage() throws Exception {
        // given
        var from = NOW.plusDays(10);
        var to = from.plusDays(1);
        save(appointment("Ended before", from.minusHours(3), from.minusHours(2), false));
        var overlapping = save(appointment("Overlapping", from.minusHours(1), from.plusHours(1), false));
        var inside = save(appointment("Inside", from.plusHours(2), null, false));
        save(appointment("Starts at end", to, null, false));

        // when / then
        mockMvc.perform(member(get(PATH + "/range", tenantId))
                        .param("from", from.toString()).param("to", to.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(2))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.items[0].id").value(overlapping.id().toString()))
                .andExpect(jsonPath("$.items[1].id").value(inside.id().toString()));
    }

    @Test
    void thatGettingAnAppointmentShouldResultIntoItsDataWithSourceOriginAndAudit() throws Exception {
        // given
        var sourceId = UUID.randomUUID();
        var appointment = save(appointment("Dentist", NOW.plusDays(1), NOW.plusDays(1).plusHours(1), false).toBuilder()
                .location("Main street").description("Bring the card").sourceId(sourceId)
                .originFrom("anna@example.org").originSubject("Dentist").build());

        // when / then
        mockMvc.perform(member(get(PATH + "/{id}", tenantId, appointment.id())))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(jsonPath("$.data.title").value("Dentist"))
                .andExpect(jsonPath("$.data.location").value("Main street"))
                .andExpect(jsonPath("$.data.description").value("Bring the card"))
                .andExpect(jsonPath("$.data.status").value("SCHEDULED"))
                .andExpect(jsonPath("$.data.source").value("MANUAL"))
                .andExpect(jsonPath("$.data.sourceId").value(sourceId.toString()))
                .andExpect(jsonPath("$.data.origin.from").value("anna@example.org"))
                .andExpect(jsonPath("$.data.origin.subject").value("Dentist"))
                .andExpect(jsonPath("$.data.edited").value(false))
                .andExpect(jsonPath("$.audit.createdBy").value("system"))
                .andExpect(jsonPath("$.audit.version").value(0));
        var plain = save(appointment("Plain", NOW.plusDays(2), null, false));
        mockMvc.perform(member(get(PATH + "/{id}", tenantId, plain.id())))
                .andExpect(jsonPath("$.data.origin").doesNotExist());
    }

    @Test
    void thatAnUnknownAppointmentShouldResultIntoNotFound() throws Exception {
        // given
        var unknown = UUID.randomUUID();

        // when / then
        mockMvc.perform(member(get(PATH + "/{id}", tenantId, unknown))).andExpect(status().isNotFound());
        mockMvc.perform(member(post(PATH + "/{id}/cancel", tenantId, unknown))).andExpect(status().isNotFound());
    }

    @Test
    void thatUpdatingAnAppointmentShouldResultIntoAnEditedAppointmentAnEventAndASignal() throws Exception {
        // given
        var appointment = save(appointment("Old", NOW.plusDays(1), null, false));

        // when
        mockMvc.perform(member(put(PATH + "/{id}", tenantId, appointment.id()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "New", "start": "2030-01-01T00:00:00Z", "end": "2030-01-02T00:00:00Z",
                                 "allDay": true, "location": "Home", "version": 0}"""))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(jsonPath("$.data.title").value("New"))
                .andExpect(jsonPath("$.data.allDay").value(true))
                .andExpect(jsonPath("$.data.location").value("Home"))
                .andExpect(jsonPath("$.data.description").doesNotExist())
                .andExpect(jsonPath("$.data.edited").value(true))
                .andExpect(jsonPath("$.audit.lastModifiedBy").value(userId.toString()))
                .andExpect(jsonPath("$.audit.version").value(1));

        // then
        var event = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publish(eq(TOPIC), eq(appointment.id()), event.capture());
        assertThat(event.getValue()).isInstanceOfSatisfying(AppointmentEventDto.class, published -> {
            assertThat(published.id()).isEqualTo(appointment.id());
            assertThat(published.data().title()).isEqualTo("New");
            assertThat(published.data().source()).isEqualTo(AppointmentSourceDto.MANUAL);
            assertThat(published.data().status()).isEqualTo(AppointmentStatusDto.SCHEDULED);
            assertThat(published.data().origin()).isNull();
        });
        verify(push).toTenant("appointments", new AppointmentChangedDto(appointment.id()));
        var stored = context.callInTenant(tenantId, () -> appointmentRepository.findById(appointment.id())).orElseThrow();
        assertThat(stored.effectiveEnd()).isEqualTo(OffsetDateTime.parse("2030-01-03T00:00:00Z"));
    }

    @Test
    void thatUpdatingAnOutdatedVersionShouldResultIntoConflictAndNoEvent() throws Exception {
        // given
        var appointment = save(appointment("Old", NOW.plusDays(1), null, false));

        // when / then
        mockMvc.perform(member(put(PATH + "/{id}", tenantId, appointment.id()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "New", "start": "2030-01-01T00:00:00Z", "allDay": false, "version": 7}"""))
                .andExpect(status().isConflict());
        verify(eventPublisher, never()).publish(any(), any(), any());
        verify(push, never()).toTenant(any(), any());
    }

    @Test
    void thatAnInvalidUpdateShouldResultIntoBadRequest() throws Exception {
        // given
        var appointment = save(appointment("Old", NOW.plusDays(1), null, false));

        // when / then
        for (var body : List.of(
                """
                {"title": " ", "start": "2030-01-01T00:00:00Z", "allDay": false, "version": 0}""",
                """
                {"title": "New", "allDay": false, "version": 0}""",
                """
                {"title": "New", "start": "2030-01-02T00:00:00Z", "end": "2030-01-01T00:00:00Z", "allDay": false,
                 "version": 0}""")) {
            mockMvc.perform(member(put(PATH + "/{id}", tenantId, appointment.id()))
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void thatCancellingAndRestoringAnAppointmentShouldResultIntoTheStatusOnceAndNoChangeWhenRepeated() throws Exception {
        // given
        var appointment = save(appointment("Dentist", NOW.plusDays(1), null, false));

        // when / then
        mockMvc.perform(member(post(PATH + "/{id}/cancel", tenantId, appointment.id())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.cancelledDate").exists())
                .andExpect(jsonPath("$.data.edited").value(true));
        mockMvc.perform(member(post(PATH + "/{id}/cancel", tenantId, appointment.id())))
                .andExpect(jsonPath("$.audit.version").value(1));
        mockMvc.perform(member(post(PATH + "/{id}/restore", tenantId, appointment.id())))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(jsonPath("$.data.status").value("SCHEDULED"))
                .andExpect(jsonPath("$.data.cancelledDate").doesNotExist());
        mockMvc.perform(member(post(PATH + "/{id}/restore", tenantId, appointment.id())))
                .andExpect(jsonPath("$.audit.version").value(2));
        verify(push, times(2)).toTenant("appointments", new AppointmentChangedDto(appointment.id()));
    }

    @Test
    void thatTheAppointmentsOfAnotherTenantShouldResultIntoNotFound() throws Exception {
        // given
        var appointment = save(appointment("Secret", NOW.plusDays(1), null, false));
        var otherTenant = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(otherTenant, "Club"));
        var memberOfOther = jwt().jwt(token -> token.subject(userId.toString())
                .claim("andy_tenants", List.of(Map.of("id", otherTenant.toString(), "role", "OWNER"))));

        // when / then
        mockMvc.perform(get(PATH + "/{id}", tenantId, appointment.id()).with(memberOfOther))
                .andExpect(status().isNotFound());
        mockMvc.perform(get(PATH + "/{id}", otherTenant, appointment.id()).with(memberOfOther))
                .andExpect(status().isNotFound());
        mockMvc.perform(get(PATH, otherTenant).with(memberOfOther)).andExpect(jsonPath("$.totalCount").value(0));
    }

    @Test
    void thatARequestForwardedByTraefikFromTheOwnHttpsOriginShouldResultIntoNoCorsRejection() throws Exception {
        // given
        var appointment = save(appointment("Old", NOW.plusDays(1), null, false));

        // when / then
        mockMvc.perform(member(post(PATH + "/{id}/cancel", tenantId, appointment.id()))
                        .header(HttpHeaders.ORIGIN, "https://andy.internal")
                        .header("X-Forwarded-Proto", "https")
                        .header("X-Forwarded-Host", "andy.internal")
                        .header("X-Forwarded-Port", "443"))
                .andExpect(status().isOk());
    }

    @Test
    void thatTagsOfAnUpdateShouldBeNormalizedStoredReturnedAndPublished() throws Exception {
        // given
        var appointment = save(appointment("Dentist", NOW.plusDays(1), null, false));

        // when
        mockMvc.perform(member(put(PATH + "/{id}", tenantId, appointment.id()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Dentist", "start": "2030-01-01T00:00:00Z", "allDay": false,
                                 "tags": [" Health ", "#care", "health", " "], "version": 0}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tags[0]").value("care"))
                .andExpect(jsonPath("$.data.tags[1]").value("health"))
                .andExpect(jsonPath("$.data.tags.length()").value(2));

        // then
        var event = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publish(eq(TOPIC), eq(appointment.id()), event.capture());
        assertThat(((AppointmentEventDto) event.getValue()).data().tags()).containsExactly("care", "health");
        mockMvc.perform(member(get(PATH + "/{id}", tenantId, appointment.id())))
                .andExpect(jsonPath("$.data.tags.length()").value(2));
        mockMvc.perform(member(put(PATH + "/{id}", tenantId, appointment.id()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Dentist", "start": "2030-01-01T00:00:00Z", "allDay": false, "version": 1}"""))
                .andExpect(jsonPath("$.data.tags.length()").value(0));
    }

    @Test
    void thatListingByTagShouldResultIntoOnlyTheAppointmentsWithTheTagOfThePeriodAndTheTagsShouldBeListed()
            throws Exception {
        // given
        var upcoming = save(appointment("Upcoming", NOW.plusDays(1), null, false));
        var past = save(appointment("Past", NOW.minusDays(3), null, false));
        var other = save(appointment("Other", NOW.plusDays(2), null, false));
        var range = save(appointment("Range", NOW.plusDays(20), null, false));
        tagsOf(upcoming, "health", "work");
        tagsOf(past, "health");
        tagsOf(other, "home");
        tagsOf(range, "health");

        // when / then
        mockMvc.perform(member(get(PATH, tenantId)).param("tag", " #Health "))
                .andExpect(jsonPath("$.totalCount").value(2))
                .andExpect(jsonPath("$.items[0].tags").isArray());
        mockMvc.perform(member(get(PATH, tenantId)).param("tag", "health").param("period", "PAST"))
                .andExpect(jsonPath("$.totalCount").value(1))
                .andExpect(jsonPath("$.items[0].id").value(past.id().toString()));
        mockMvc.perform(member(get(PATH, tenantId)).param("tag", "health").param("period", "ALL"))
                .andExpect(jsonPath("$.totalCount").value(3));
        mockMvc.perform(member(get(PATH, tenantId)).param("tag", "unknown"))
                .andExpect(jsonPath("$.totalCount").value(0))
                .andExpect(jsonPath("$.items.length()").value(0));
        mockMvc.perform(member(get(PATH, tenantId)).param("tag", " "))
                .andExpect(jsonPath("$.totalCount").value(0));
        mockMvc.perform(member(get(PATH + "/tags", tenantId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0]").value("health"))
                .andExpect(jsonPath("$[1]").value("home"))
                .andExpect(jsonPath("$[2]").value("work"))
                .andExpect(jsonPath("$.length()").value(3));
        mockMvc.perform(member(get(PATH + "/range", tenantId))
                        .param("from", range.start().minusHours(1).toString())
                        .param("to", range.start().plusHours(1).toString()))
                .andExpect(jsonPath("$.items[0].tags[0]").value("health"));
    }

    private void tagsOf(Appointment appointment, String... tags) {
        context.runInTenant(tenantId, () -> transactionTemplate
                .executeWithoutResult(status -> appointmentTags.replace(appointment, List.of(tags))));
    }

    private Appointment appointment(String title, OffsetDateTime start, OffsetDateTime end, boolean allDay) {
        var last = end == null ? start : end;
        return Appointment.builder()
                .source(AppointmentSource.MANUAL)
                .title(title)
                .start(start)
                .end(end)
                .allDay(allDay)
                .effectiveEnd(allDay ? last.plusDays(1) : last)
                .status(AppointmentStatus.SCHEDULED)
                .edited(false)
                .build();
    }

    private Appointment save(Appointment appointment) {
        return context.callInTenant(tenantId, () -> appointmentRepository.save(appointment));
    }

    private MockHttpServletRequestBuilder member(MockHttpServletRequestBuilder request) {
        return request.with(jwt().jwt(token -> token.subject(userId.toString())
                .claim("andy_tenants", List.of(Map.of("id", tenantId.toString(), "role", "MEMBER")))));
    }
}
