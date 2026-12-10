package de.kirchrath.andy.invoice;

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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.invoice.api.InvoiceEventDto;
import de.kirchrath.andy.invoice.converter.InvoiceConverter;
import de.kirchrath.andy.invoice.dto.InvoiceChangedDto;
import de.kirchrath.andy.platform.api.ElementTaskEventDto;
import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.api.Push;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class InvoiceIntegrationTest {

    private static final String PATH = "/t/{tenantId}/invoices";
    private static final LocalDate TODAY = LocalDate.now();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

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

    private static String telekom(LocalDate due, UUID contractId) {
        return "{\"sender\": \"Telekom\", \"invoiceNumber\": \"R-1\", \"amount\": 59.90, \"currency\": \"EUR\", \"invoiceDate\": \""
                + TODAY + "\"" + (due == null ? "" : ", \"dueDate\": \"" + due + "\"")
                + (contractId == null ? "" : ", \"contractId\": \"" + contractId + "\"") + "}";
    }

    private UUID create(String body) throws Exception {
        var response = mockMvc.perform(member(post(PATH, tenantId)).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return UUID.fromString(response.replaceAll(".*\"id\":\"([^\"]+)\".*", "$1"));
    }

    private UUID createContract() throws Exception {
        var response = mockMvc.perform(member(post("/t/{tenantId}/contracts", tenantId)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\": \"Internet\"}")).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return UUID.fromString(response.replaceAll(".*\"id\":\"([^\"]+)\".*", "$1"));
    }

    private ElementTaskEventDto lastTask(UUID invoiceId) {
        var task = ArgumentCaptor.forClass(ElementTaskEventDto.class);
        verify(eventPublisher, atLeastOnce()).publish(eq("andy_invoice_task"), eq(InvoiceConverter.taskIdOf(invoiceId)), task.capture());
        return task.getValue();
    }

    @Test
    void thatCreatingAnInvoiceShouldPublishItAndTheTaskToPayItDueOnItsDueDate() throws Exception {
        // when
        var id = create(telekom(TODAY.plusDays(14), null));

        // then
        mockMvc.perform(member(get(PATH + "/{id}", tenantId, id)))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(jsonPath("$.data.sender").value("Telekom"))
                .andExpect(jsonPath("$.data.invoiceNumber").value("R-1"))
                .andExpect(jsonPath("$.data.amount").value(59.9))
                .andExpect(jsonPath("$.data.currency").value("EUR"))
                .andExpect(jsonPath("$.data.dueDate").value(TODAY.plusDays(14).toString()))
                .andExpect(jsonPath("$.data.status").value("OPEN"))
                .andExpect(jsonPath("$.data.edited").value(false))
                .andExpect(jsonPath("$.data.deleted").value(false))
                .andExpect(jsonPath("$.audit.createdBy").value(userId.toString()));
        var invoice = ArgumentCaptor.forClass(InvoiceEventDto.class);
        verify(eventPublisher).publish(eq("andy_invoice_invoice"), eq(id), invoice.capture());
        assertThat(invoice.getValue().data().sender()).isEqualTo("Telekom");
        assertThat(lastTask(id)).satisfies(task -> {
            assertThat(task.sourceId()).isEqualTo(id);
            assertThat(task.triggeredBy()).isEqualTo(userId.toString());
            assertThat(task.title()).isEqualTo("Rechnung bezahlen: Telekom");
            assertThat(task.description()).isEqualTo("Betrag: 59.90 EUR");
            assertThat(task.dueDate().toLocalDate()).isEqualTo(TODAY.plusDays(14));
            assertThat(task.closed()).isFalse();
        });
        verify(push).toTenant("invoices", new InvoiceChangedDto(id));
    }

    @Test
    void thatAnInvoiceWithoutAmountAndDueDateShouldHaveAnOpenTaskWithoutThem() throws Exception {
        // when
        var id = create("{\"sender\": \"Gym\"}");
        var withAmountOnly = create("{\"sender\": \"Water\", \"amount\": 5}");

        // then
        mockMvc.perform(member(get(PATH + "/{id}", tenantId, id)))
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(jsonPath("$.data.amount").doesNotExist());
        assertThat(lastTask(id)).satisfies(task -> {
            assertThat(task.closed()).isFalse();
            assertThat(task.description()).isNull();
            assertThat(task.dueDate()).isNull();
        });
        assertThat(lastTask(withAmountOnly).description()).isEqualTo("Betrag: 5");
    }

    @Test
    void thatAContractMustExistAndAnInvoiceCanBeListedByIt() throws Exception {
        // given
        var contract = createContract();
        var other = createContract();

        // when / then
        mockMvc.perform(member(post(PATH, tenantId)).contentType(MediaType.APPLICATION_JSON).content(telekom(null, UUID.randomUUID())))
                .andExpect(status().isBadRequest());
        var id = create(telekom(null, contract));
        create(telekom(null, other));
        create(telekom(null, null));
        mockMvc.perform(member(get(PATH, tenantId)).param("contractId", contract.toString()))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value(id.toString()))
                .andExpect(jsonPath("$.items[0].data.contractId").value(contract.toString()));
        mockMvc.perform(member(get(PATH, tenantId))).andExpect(jsonPath("$.items.length()").value(3));
    }

    @Test
    void thatUpdatingShouldCheckTheVersionTheContentAndTheNewContractOnly() throws Exception {
        // given
        var contract = createContract();
        var id = create(telekom(null, contract));

        // when / then
        update(id, telekom(TODAY.plusDays(3), contract), 0)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.edited").value(true))
                .andExpect(jsonPath("$.data.dueDate").value(TODAY.plusDays(3).toString()));
        update(id, telekom(null, contract), 0).andExpect(status().isConflict());
        update(id, "{\"sender\": \" \"}", 1).andExpect(status().isBadRequest());
        update(id, telekom(null, UUID.randomUUID()), 1).andExpect(status().isBadRequest());
        update(id, telekom(null, null), 1).andExpect(jsonPath("$.data.contractId").doesNotExist());
        update(UUID.randomUUID(), telekom(null, null), 0).andExpect(status().isNotFound());
        assertThat(lastTask(id).dueDate()).isNull();
    }

    private ResultActions update(UUID id, String content, long version) throws Exception {
        return mockMvc.perform(member(put(PATH + "/{id}", tenantId, id)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\": " + content + ", \"version\": " + version + "}"));
    }

    @Test
    void thatPayingAndCancellingShouldCloseTheTaskAndReopeningShouldOpenItAgain() throws Exception {
        // given
        var id = create(telekom(TODAY.plusDays(14), null));
        clearInvocations(eventPublisher);

        // when / then
        mockMvc.perform(member(post(PATH + "/{id}/pay", tenantId, id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PAID"))
                .andExpect(jsonPath("$.data.paidDate").value(TODAY.toString()))
                .andExpect(jsonPath("$.data.edited").value(false));
        assertThat(lastTask(id).closed()).isTrue();
        clearInvocations(eventPublisher);
        mockMvc.perform(member(post(PATH + "/{id}/pay", tenantId, id))).andExpect(status().isOk());
        verify(eventPublisher, never()).publish(any(), any(), any());
        mockMvc.perform(member(post(PATH + "/{id}/reopen", tenantId, id)))
                .andExpect(jsonPath("$.data.status").value("OPEN"))
                .andExpect(jsonPath("$.data.paidDate").doesNotExist());
        assertThat(lastTask(id).closed()).isFalse();
        mockMvc.perform(member(post(PATH + "/{id}/cancel", tenantId, id)))
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));
        assertThat(lastTask(id).closed()).isTrue();
        mockMvc.perform(member(post(PATH + "/{id}/pay", tenantId, UUID.randomUUID()))).andExpect(status().isNotFound());
    }

    @Test
    void thatTheListShouldShowOpenInvoicesDueSoonestFirstThenThoseWithoutDueDateThenTheOthersNewestFirstAndFilterByStatus() throws Exception {
        // given
        var later = create(telekom(TODAY.plusDays(20), null));
        var none = create("{\"sender\": \"B none\"}");
        var soon = create(telekom(TODAY.plusDays(2), null));
        var paid = create(telekom(TODAY.plusDays(1), null));
        mockMvc.perform(member(post(PATH + "/{id}/pay", tenantId, paid))).andExpect(status().isOk());
        var cancelled = create(telekom(null, null));
        mockMvc.perform(member(post(PATH + "/{id}/cancel", tenantId, cancelled))).andExpect(status().isOk());

        // when / then
        mockMvc.perform(member(get(PATH, tenantId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(5))
                .andExpect(jsonPath("$.items[0].id").value(soon.toString()))
                .andExpect(jsonPath("$.items[1].id").value(later.toString()))
                .andExpect(jsonPath("$.items[2].id").value(none.toString()))
                .andExpect(jsonPath("$.items[3].id").value(cancelled.toString()))
                .andExpect(jsonPath("$.items[4].id").value(paid.toString()));
        mockMvc.perform(member(get(PATH, tenantId)).param("status", "PAID"))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value(paid.toString()));
    }

    @Test
    void thatDeletingAnInvoiceShouldPublishItsLastEventAndCloseItsTask() throws Exception {
        // given
        var id = create(telekom(null, null));
        clearInvocations(eventPublisher, push);

        // when
        mockMvc.perform(member(delete(PATH + "/{id}", tenantId, id))).andExpect(status().isNoContent());

        // then
        var invoice = ArgumentCaptor.forClass(InvoiceEventDto.class);
        verify(eventPublisher).publish(eq("andy_invoice_invoice"), eq(id), invoice.capture());
        assertThat(invoice.getValue().data().deleted()).isTrue();
        assertThat(lastTask(id).closed()).isTrue();
        verify(push).toTenant("invoices", new InvoiceChangedDto(id));
        mockMvc.perform(member(get(PATH + "/{id}", tenantId, id))).andExpect(status().isNotFound());
        mockMvc.perform(member(delete(PATH + "/{id}", tenantId, id))).andExpect(status().isNotFound());
    }

    @Test
    void thatANonMemberShouldSeeNothingAndARequestForwardedByTraefikShouldResultIntoNoCorsRejection() throws Exception {
        // when / then
        mockMvc.perform(get(PATH, tenantId).with(jwt().jwt(token -> token.subject("x")
                        .claim("andy_tenants", List.of())))).andExpect(status().isNotFound());
        mockMvc.perform(get(PATH, tenantId)).andExpect(status().isUnauthorized());
        mockMvc.perform(member(post(PATH, tenantId)).contentType(MediaType.APPLICATION_JSON).content("{\"sender\": \"A\"}")
                        .header(HttpHeaders.ORIGIN, "https://andy.internal")
                        .header("X-Forwarded-Proto", "https")
                        .header("X-Forwarded-Host", "andy.internal")
                        .header("X-Forwarded-Port", "443"))
                .andExpect(status().isCreated());
        verify(push, atLeastOnce()).toTenant(eq("invoices"), any(InvoiceChangedDto.class));
    }

    private MockHttpServletRequestBuilder member(MockHttpServletRequestBuilder request) {
        return request.with(jwt().jwt(token -> token.subject(userId.toString())
                .claim("andy_tenants", List.of(Map.of("id", tenantId.toString(), "role", "MEMBER")))));
    }
}
