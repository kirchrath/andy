package de.kirchrath.andy.shopping;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.api.Push;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.shopping.api.ShoppingItemEventDto;
import de.kirchrath.andy.shopping.data.repository.ShoppingItemRepository;
import de.kirchrath.andy.shopping.dto.ShoppingItemChangedDto;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class ShoppingIntegrationTest {

    private static final String PATH = "/t/{tenantId}/shopping-items";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private ShoppingItemRepository repository;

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

    private UUID add(String text, Integer quantity) throws Exception {
        var body = quantity == null ? "{\"text\": \"" + text + "\"}" : "{\"text\": \"" + text + "\", \"quantity\": " + quantity + "}";
        var response = mockMvc.perform(member(post(PATH, tenantId)).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return UUID.fromString(response.replaceAll(".*\"id\":\"([^\"]+)\".*", "$1"));
    }

    @Test
    void thatAddingAnItemShouldResultIntoOneWithQuantityOneAndAnEventAndASignal() throws Exception {
        // when
        var id = add(" Milk ", null);

        // then
        mockMvc.perform(member(get(PATH, tenantId)))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value(id.toString()))
                .andExpect(jsonPath("$.items[0].data.text").value("Milk"))
                .andExpect(jsonPath("$.items[0].data.quantity").value(1))
                .andExpect(jsonPath("$.items[0].data.checked").value(false))
                .andExpect(jsonPath("$.items[0].data.deleted").value(false))
                .andExpect(jsonPath("$.items[0].audit.createdBy").value(userId.toString()));
        var event = ArgumentCaptor.forClass(ShoppingItemEventDto.class);
        verify(eventPublisher).publish(eq("andy_shopping_item"), eq(id), event.capture());
        assertThat(event.getValue().data().text()).isEqualTo("Milk");
        verify(push).toTenant("shopping", new ShoppingItemChangedDto(id));
    }

    @Test
    void thatAnOpenItemOfTheSameTextShouldGetTheQuantityAddedAndACheckedOneNot() throws Exception {
        // given
        var first = add("Milk", 2);

        // when
        var again = add("  milk  ", 3);
        mockMvc.perform(member(post(PATH + "/{id}/check", tenantId, first))).andExpect(status().isOk());
        var next = add("MILK", null);

        // then
        assertThat(again).isEqualTo(first);
        assertThat(next).isNotEqualTo(first);
        mockMvc.perform(member(get(PATH, tenantId)))
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].id").value(next.toString()))
                .andExpect(jsonPath("$.items[0].data.quantity").value(1))
                .andExpect(jsonPath("$.items[1].id").value(first.toString()))
                .andExpect(jsonPath("$.items[1].data.quantity").value(5))
                .andExpect(jsonPath("$.items[1].data.checked").value(true));
    }

    @Test
    void thatCheckingAndUncheckingShouldBeIdempotentAndKeepCheckedItemsAfterOpenOnesLastCheckedFirst() throws Exception {
        // given
        var a = add("A", null);
        var b = add("B", null);
        var c = add("C", null);

        // when
        mockMvc.perform(member(post(PATH + "/{id}/check", tenantId, a))).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.checked").value(true)).andExpect(jsonPath("$.data.checkedDate").exists());
        mockMvc.perform(member(post(PATH + "/{id}/check", tenantId, a))).andExpect(status().isOk());
        mockMvc.perform(member(post(PATH + "/{id}/check", tenantId, b))).andExpect(status().isOk());
        mockMvc.perform(member(post(PATH + "/{id}/uncheck", tenantId, c))).andExpect(status().isOk());

        // then
        mockMvc.perform(member(get(PATH, tenantId)))
                .andExpect(jsonPath("$.items[0].id").value(c.toString()))
                .andExpect(jsonPath("$.items[1].id").value(b.toString()))
                .andExpect(jsonPath("$.items[2].id").value(a.toString()));
        mockMvc.perform(member(post(PATH + "/{id}/uncheck", tenantId, a))).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.checked").value(false)).andExpect(content().string(not(containsString("checkedDate"))));
    }

    @Test
    void thatUpdatingShouldChangeTextAndQuantityAndRejectAStaleVersionAndInvalidData() throws Exception {
        // given
        var id = add("Milk", null);

        // when / then
        mockMvc.perform(member(put(PATH + "/{id}", tenantId, id)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\": \"Oat milk\", \"quantity\": 4, \"version\": 0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.text").value("Oat milk"))
                .andExpect(jsonPath("$.data.quantity").value(4));
        mockMvc.perform(member(put(PATH + "/{id}", tenantId, id)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\": \"Milk\", \"quantity\": 1, \"version\": 0}"))
                .andExpect(status().isConflict());
        for (var body : List.of("{\"text\": \" \", \"quantity\": 1, \"version\": 1}",
                "{\"text\": \"A\", \"quantity\": 0, \"version\": 1}", "{\"text\": \"A\", \"quantity\": 1}")) {
            mockMvc.perform(member(put(PATH + "/{id}", tenantId, id)).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        for (var body : List.of("{\"text\": \"\"}", "{\"text\": \"A\", \"quantity\": 1000}", "{\"text\": \"A\", \"quantity\": 0}")) {
            mockMvc.perform(member(post(PATH, tenantId)).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void thatDeletingAnItemAndRemovingTheCheckedOnesShouldPublishTheirLastEvent() throws Exception {
        // given
        var a = add("A", null);
        var b = add("B", null);
        var c = add("C", null);
        mockMvc.perform(member(post(PATH + "/{id}/check", tenantId, b))).andExpect(status().isOk());
        clearInvocations(eventPublisher, push);

        // when
        mockMvc.perform(member(delete(PATH + "/{id}", tenantId, a))).andExpect(status().isNoContent());
        mockMvc.perform(member(delete(PATH + "/checked", tenantId))).andExpect(status().isNoContent());

        // then
        mockMvc.perform(member(get(PATH, tenantId))).andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value(c.toString()));
        var events = ArgumentCaptor.forClass(ShoppingItemEventDto.class);
        verify(eventPublisher).publish(eq("andy_shopping_item"), eq(a), events.capture());
        verify(eventPublisher).publish(eq("andy_shopping_item"), eq(b), events.capture());
        assertThat(events.getAllValues()).allSatisfy(event -> assertThat(event.data().deleted()).isTrue());
        verify(push).toTenant("shopping", new ShoppingItemChangedDto(a));
        verify(push).toTenant("shopping", new ShoppingItemChangedDto(b));
        mockMvc.perform(member(delete(PATH + "/{id}", tenantId, a))).andExpect(status().isNotFound());
        mockMvc.perform(member(post(PATH + "/{id}/check", tenantId, a))).andExpect(status().isNotFound());
        mockMvc.perform(member(put(PATH + "/{id}", tenantId, a)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"text\": \"A\", \"quantity\": 1, \"version\": 0}")).andExpect(status().isNotFound());
        assertThat(context.callInTenant(tenantId, () -> repository.findAll())).hasSize(1);
    }

    @Test
    void thatANonMemberShouldSeeNothingAndARequestForwardedByTraefikShouldResultIntoNoCorsRejection() throws Exception {
        // when / then
        mockMvc.perform(get(PATH, tenantId).with(jwt().jwt(token -> token.subject("x")
                        .claim("andy_tenants", List.of())))).andExpect(status().isNotFound());
        mockMvc.perform(get(PATH, tenantId)).andExpect(status().isUnauthorized());
        mockMvc.perform(member(post(PATH, tenantId)).contentType(MediaType.APPLICATION_JSON).content("{\"text\": \"A\"}")
                        .header(HttpHeaders.ORIGIN, "https://andy.internal")
                        .header("X-Forwarded-Proto", "https")
                        .header("X-Forwarded-Host", "andy.internal")
                        .header("X-Forwarded-Port", "443"))
                .andExpect(status().isCreated());
        verify(push).toTenant(eq("shopping"), any(ShoppingItemChangedDto.class));
    }

    private MockHttpServletRequestBuilder member(MockHttpServletRequestBuilder request) {
        return request.with(jwt().jwt(token -> token.subject(userId.toString())
                .claim("andy_tenants", List.of(Map.of("id", tenantId.toString(), "role", "MEMBER")))));
    }
}
