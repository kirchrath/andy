package de.kirchrath.andy.contract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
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
import de.kirchrath.andy.contract.api.ContractEventDto;
import de.kirchrath.andy.platform.api.ElementTaskEventDto;
import de.kirchrath.andy.contract.converter.ContractConverter;
import de.kirchrath.andy.contract.dto.ContractChangedDto;
import de.kirchrath.andy.contract.services.ContractApplicationService;
import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.api.Push;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class ContractIntegrationTest {

    private static final String PATH = "/t/{tenantId}/contracts";
    private static final LocalDate TODAY = LocalDate.now();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private ContractApplicationService applicationService;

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

    /** Runs for twelve months from six months ago with three months' notice: the last day to give notice is in three months. */
    private static String internet() {
        return body("Internet", TODAY.minusMonths(6) + "\", \"durationMonths\": 12, \"noticeAmount\": 3, \"noticeUnit\": \"MONTHS", null);
    }

    private static String body(String title, String startAndRest, String extra) {
        return "{\"title\": \"" + title + "\", \"provider\": \"Telekom\", \"startDate\": \"" + startAndRest + "\""
                + (extra == null ? "" : ", " + extra) + "}";
    }

    private UUID create(String body) throws Exception {
        var response = mockMvc.perform(member(post(PATH, tenantId)).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return UUID.fromString(response.replaceAll(".*\"id\":\"([^\"]+)\".*", "$1"));
    }

    private static LocalDate expectedDeadline() {
        return TODAY.minusMonths(6).plusMonths(12).minusDays(1).minusMonths(3);
    }

    @Test
    void thatCreatingAContractShouldComputeTheNextCancellationDateAndPublishTheContractAndItsTask() throws Exception {
        // when
        var id = create(internet().replace("}", ", \"costAmount\": 29.99, \"costCurrency\": \"EUR\", \"costInterval\": \"MONTHLY\"}"));

        // then
        mockMvc.perform(member(get(PATH + "/{id}", tenantId, id)))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(jsonPath("$.data.title").value("Internet"))
                .andExpect(jsonPath("$.data.provider").value("Telekom"))
                .andExpect(jsonPath("$.data.costAmount").value(29.99))
                .andExpect(jsonPath("$.data.costInterval").value("MONTHLY"))
                .andExpect(jsonPath("$.data.noticeUnit").value("MONTHS"))
                .andExpect(jsonPath("$.data.nextCancellationDate").value(expectedDeadline().toString()))
                .andExpect(jsonPath("$.data.cancellationDateSetByMember").value(false))
                .andExpect(jsonPath("$.data.leadWeeks").value(4))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.edited").value(false))
                .andExpect(jsonPath("$.data.deleted").value(false))
                .andExpect(jsonPath("$.audit.createdBy").value(userId.toString()));
        var contract = ArgumentCaptor.forClass(ContractEventDto.class);
        verify(eventPublisher).publish(eq("andy_contract_contract"), eq(id), contract.capture());
        assertThat(contract.getValue().data().title()).isEqualTo("Internet");
        var task = ArgumentCaptor.forClass(ElementTaskEventDto.class);
        verify(eventPublisher).publish(eq("andy_contract_task"), eq(ContractConverter.taskIdOf(id)), task.capture());
        assertThat(task.getValue()).satisfies(event -> {
            assertThat(event.sourceId()).isEqualTo(id);
            assertThat(event.triggeredBy()).isEqualTo(userId.toString());
            assertThat(event.title()).isEqualTo("Vertrag kündigen: Internet");
            assertThat(event.description()).isEqualTo("Kündigung spätestens am " + expectedDeadline() + " (Telekom)");
            assertThat(event.dueDate().toLocalDate()).isEqualTo(expectedDeadline().minusWeeks(4));
            assertThat(event.closed()).isFalse();
        });
        verify(push).toTenant("contracts", new ContractChangedDto(id));
    }

    @Test
    void thatAContractWithoutDatesShouldHaveNoNextCancellationDateAndAClosedTask() throws Exception {
        // when
        var id = create("{\"title\": \"Gym\"}");

        // then
        mockMvc.perform(member(get(PATH + "/{id}", tenantId, id)))
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(jsonPath("$.data.nextCancellationDate").doesNotExist())
                .andExpect(jsonPath("$.data.provider").doesNotExist());
        var task = ArgumentCaptor.forClass(ElementTaskEventDto.class);
        verify(eventPublisher).publish(eq("andy_contract_task"), eq(ContractConverter.taskIdOf(id)), task.capture());
        assertThat(task.getValue().closed()).isTrue();
        assertThat(task.getValue().dueDate()).isNull();
        assertThat(task.getValue().description()).isNull();
    }

    @Test
    void thatAMemberCanSetTheCancellationDateWhileItIsAheadAndAPastOneIsIgnored() throws Exception {
        // given
        var id = create(internet());
        var ahead = TODAY.plusDays(10);

        // when
        var version = update(id, internet().replace("}", ", \"cancellationDate\": \"" + ahead + "\", \"leadWeeks\": 2}"), 0)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.nextCancellationDate").value(ahead.toString()))
                .andExpect(jsonPath("$.data.cancellationDateSetByMember").value(true))
                .andExpect(jsonPath("$.data.leadWeeks").value(2))
                .andExpect(jsonPath("$.data.edited").value(true))
                .andReturn().getResponse().getContentAsString().replaceAll(".*\"version\":(\\d+).*", "$1");

        // then
        update(id, internet().replace("}", ", \"cancellationDate\": \"" + TODAY.minusDays(1) + "\"}"), Long.parseLong(version))
                .andExpect(jsonPath("$.data.nextCancellationDate").value(expectedDeadline().toString()))
                .andExpect(jsonPath("$.data.cancellationDateSetByMember").value(false))
                .andExpect(jsonPath("$.data.leadWeeks").value(4));
        update(id, internet(), 0).andExpect(status().isConflict());
        update(id, "{\"title\": \" \"}", 1).andExpect(status().isBadRequest());
        update(UUID.randomUUID(), internet(), 0).andExpect(status().isNotFound());
    }

    private org.springframework.test.web.servlet.ResultActions update(UUID id, String content, long version) throws Exception {
        return mockMvc.perform(member(put(PATH + "/{id}", tenantId, id)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\": " + content + ", \"version\": " + version + "}"));
    }

    @Test
    void thatTerminatingShouldCloseTheTaskAndAPassedEndDateShouldMeanEndedAndReactivatingShouldOpenItAgain() throws Exception {
        // given
        var id = create(internet());
        clearInvocations(eventPublisher);

        // when / then
        mockMvc.perform(member(post(PATH + "/{id}/terminate", tenantId, id)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"endDate\": \"" + TODAY.plusDays(30) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("TERMINATED"))
                .andExpect(jsonPath("$.data.endDate").value(TODAY.plusDays(30).toString()))
                .andExpect(jsonPath("$.data.edited").value(false));
        var task = ArgumentCaptor.forClass(ElementTaskEventDto.class);
        verify(eventPublisher).publish(eq("andy_contract_task"), any(), task.capture());
        assertThat(task.getValue().closed()).isTrue();
        mockMvc.perform(member(post(PATH + "/{id}/terminate", tenantId, id)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"endDate\": \"" + TODAY.minusDays(1) + "\"}"))
                .andExpect(jsonPath("$.data.status").value("ENDED"));
        mockMvc.perform(member(post(PATH + "/{id}/terminate", tenantId, id)).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        clearInvocations(eventPublisher);
        mockMvc.perform(member(post(PATH + "/{id}/reactivate", tenantId, id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.endDate").doesNotExist());
        var reopened = ArgumentCaptor.forClass(ElementTaskEventDto.class);
        verify(eventPublisher).publish(eq("andy_contract_task"), any(), reopened.capture());
        assertThat(reopened.getValue().closed()).isFalse();
        mockMvc.perform(member(post(PATH + "/{id}/reactivate", tenantId, UUID.randomUUID()))).andExpect(status().isNotFound());
    }

    @Test
    void thatTheListShouldShowRunningContractsByTheirNextCancellationDateThenThoseWithoutOneAndTheTerminatedLast() throws Exception {
        // given
        var later = create("{\"title\": \"B later\", \"startDate\": \"" + TODAY.minusMonths(1)
                + "\", \"durationMonths\": 12, \"noticeAmount\": 1, \"noticeUnit\": \"MONTHS\"}");
        var none = create("{\"title\": \"A none\"}");
        var noneToo = create("{\"title\": \"b none\"}");
        var sooner = create(body("C sooner", TODAY.minusMonths(11) + "\", \"durationMonths\": 12, \"noticeAmount\": 1, \"noticeUnit\": \"WEEKS", null));
        var terminated = create(internet());
        mockMvc.perform(member(post(PATH + "/{id}/terminate", tenantId, terminated)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"endDate\": \"" + TODAY.plusDays(1) + "\"}")).andExpect(status().isOk());

        // when / then
        mockMvc.perform(member(get(PATH, tenantId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(5))
                .andExpect(jsonPath("$.items[0].id").value(sooner.toString()))
                .andExpect(jsonPath("$.items[1].id").value(later.toString()))
                .andExpect(jsonPath("$.items[2].id").value(none.toString()))
                .andExpect(jsonPath("$.items[3].id").value(noneToo.toString()))
                .andExpect(jsonPath("$.items[4].id").value(terminated.toString()));
    }

    @Test
    void thatDeletingAContractShouldPublishItsLastEventAndCloseItsTask() throws Exception {
        // given
        var id = create(internet());
        clearInvocations(eventPublisher, push);

        // when
        mockMvc.perform(member(delete(PATH + "/{id}", tenantId, id))).andExpect(status().isNoContent());

        // then
        var contract = ArgumentCaptor.forClass(ContractEventDto.class);
        verify(eventPublisher).publish(eq("andy_contract_contract"), eq(id), contract.capture());
        assertThat(contract.getValue().data().deleted()).isTrue();
        var task = ArgumentCaptor.forClass(ElementTaskEventDto.class);
        verify(eventPublisher).publish(eq("andy_contract_task"), eq(ContractConverter.taskIdOf(id)), task.capture());
        assertThat(task.getValue().closed()).isTrue();
        verify(push).toTenant("contracts", new ContractChangedDto(id));
        mockMvc.perform(member(get(PATH + "/{id}", tenantId, id))).andExpect(status().isNotFound());
        mockMvc.perform(member(delete(PATH + "/{id}", tenantId, id))).andExpect(status().isNotFound());
    }

    @Test
    void thatRefreshingShouldSendTheTaskOfEveryRunningContractWithADateAgain() throws Exception {
        // given
        var running = create(internet());
        create("{\"title\": \"No date\"}");
        var terminated = create(internet());
        mockMvc.perform(member(post(PATH + "/{id}/terminate", tenantId, terminated)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"endDate\": \"" + TODAY.plusDays(1) + "\"}")).andExpect(status().isOk());
        clearInvocations(eventPublisher, push);

        // when
        context.runInTenant(tenantId, applicationService::refreshTasks);

        // then
        var task = ArgumentCaptor.forClass(ElementTaskEventDto.class);
        verify(eventPublisher).publish(eq("andy_contract_task"), any(), task.capture());
        assertThat(task.getValue().sourceId()).isEqualTo(running);
        assertThat(task.getValue().closed()).isFalse();
        verify(eventPublisher, never()).publish(eq("andy_contract_contract"), any(), any());
        verify(push, never()).toTenant(any(), any());
    }

    @Test
    void thatANonMemberShouldSeeNothingAndARequestForwardedByTraefikShouldResultIntoNoCorsRejection() throws Exception {
        // when / then
        mockMvc.perform(get(PATH, tenantId).with(jwt().jwt(token -> token.subject("x")
                        .claim("andy_tenants", List.of())))).andExpect(status().isNotFound());
        mockMvc.perform(get(PATH, tenantId)).andExpect(status().isUnauthorized());
        mockMvc.perform(member(post(PATH, tenantId)).contentType(MediaType.APPLICATION_JSON).content("{\"title\": \"A\"}")
                        .header(HttpHeaders.ORIGIN, "https://andy.internal")
                        .header("X-Forwarded-Proto", "https")
                        .header("X-Forwarded-Host", "andy.internal")
                        .header("X-Forwarded-Port", "443"))
                .andExpect(status().isCreated());
        verify(push, atLeastOnce()).toTenant(eq("contracts"), any(ContractChangedDto.class));
    }

    private MockHttpServletRequestBuilder member(MockHttpServletRequestBuilder request) {
        return request.with(jwt().jwt(token -> token.subject(userId.toString())
                .claim("andy_tenants", List.of(Map.of("id", tenantId.toString(), "role", "MEMBER")))));
    }
}
