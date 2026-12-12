package de.kirchrath.andy.admin.inbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.jayway.jsonpath.JsonPath;

import de.kirchrath.andy.admin.TestcontainersConfig;
import de.kirchrath.andy.admin.data.entity.Tenant;
import de.kirchrath.andy.admin.data.entity.TenantStatus;
import de.kirchrath.andy.admin.data.repository.TenantRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class TenantControllerTest {

    private static final long TEN_MIB = 10_485_760L;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TenantRepository tenantRepository;

    @BeforeEach
    void setUp() {
        tenantRepository.deleteAll();
    }

    private static RequestPostProcessor operator() {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_operator"));
    }

    private Tenant save(String name, TenantStatus status) {
        return tenantRepository.save(Tenant.builder()
                .name(name)
                .maxFileSizeBytes(TEN_MIB)
                .ownerEmail(name.toLowerCase() + "@example.org")
                .status(status)
                .build());
    }

    @Test
    void thatCreatingATenantShouldResultIntoAProvisioningTenantWithTheDefaultFileSize() throws Exception {
        // given
        var body = """
                {"name": "Family", "ownerEmail": "owner@example.org", "note": "Paid until May"}
                """;

        // when
        var result = mockMvc.perform(post("/tenants").with(operator())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn();

        // then
        var id = UUID.fromString(JsonPath.read(result.getResponse().getContentAsString(), "$.id"));
        mockMvc.perform(get("/tenants/{id}", id).with(operator()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Family"))
                .andExpect(jsonPath("$.data.maxFileSizeBytes").value(TEN_MIB))
                .andExpect(jsonPath("$.data.ownerEmail").value("owner@example.org"))
                .andExpect(jsonPath("$.data.note").value("Paid until May"))
                .andExpect(jsonPath("$.data.status").value("PROVISIONING"))
                .andExpect(jsonPath("$.audit.version").value(0))
                .andExpect(jsonPath("$.audit.createdBy").value("user"))
                .andExpect(jsonPath("$.audit.lastModifiedBy").value("user"))
                .andExpect(content().string(not(containsString(":null"))));
    }

    @Test
    void thatCreatingATenantWithoutOllamaShouldResultIntoOllamaNotAllowed() throws Exception {
        // given
        var body = """
                {"name": "Club", "ownerEmail": "owner@example.org"}
                """;

        // when
        mockMvc.perform(post("/tenants").with(operator()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());

        // then
        assertThat(tenantRepository.findAll()).singleElement()
                .satisfies(tenant -> assertThat(tenant.ollamaAllowed()).isFalse());
    }

    @Test
    void thatCreatingATenantWithOllamaShouldResultIntoOllamaAllowed() throws Exception {
        // given
        var body = """
                {"name": "Club", "ownerEmail": "owner@example.org", "ollamaAllowed": true}
                """;

        // when
        mockMvc.perform(post("/tenants").with(operator()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());

        // then
        assertThat(tenantRepository.findAll()).singleElement()
                .satisfies(tenant -> assertThat(tenant.ollamaAllowed()).isTrue());
    }

    @Test
    void thatCreatingATenantWithAFileSizeShouldResultIntoThatFileSize() throws Exception {
        // given
        var body = """
                {"name": "Club", "ownerEmail": "owner@example.org", "maxFileSizeBytes": 1024}
                """;

        // when
        mockMvc.perform(post("/tenants").with(operator()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());

        // then
        assertThat(tenantRepository.findAll()).singleElement()
                .satisfies(tenant -> assertThat(tenant.maxFileSizeBytes()).isEqualTo(1024));
    }

    @Test
    void thatCreatingATenantWithAnInvalidEmailShouldResultIntoBadRequest() throws Exception {
        // given
        var body = """
                {"name": "Club", "ownerEmail": "no mail"}
                """;

        // when / then
        mockMvc.perform(post("/tenants").with(operator()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    void thatListingTenantsShouldResultIntoTheTenantsByName() throws Exception {
        // given
        var club = save("Club", TenantStatus.ACTIVE);
        var family = save("Family", TenantStatus.LOCKED);
        var association = save("Association", TenantStatus.PROVISIONING);

        // when / then
        mockMvc.perform(get("/tenants").param("page", "0").param("size", "10").with(operator()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(
                        association.id().toString(), club.id().toString(), family.id().toString())))
                .andExpect(jsonPath("$.items[1].ownerEmail").value("club@example.org"))
                .andExpect(jsonPath("$.items[1].status").value("ACTIVE"))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.totalCount").value(3))
                .andExpect(content().string(not(containsString(":null"))));
    }

    @Test
    void thatGettingAnUnknownTenantShouldResultIntoNotFound() throws Exception {
        // given / when / then
        mockMvc.perform(get("/tenants/{id}", UUID.randomUUID()).with(operator()))
                .andExpect(status().isNotFound());
    }

    @Test
    void thatUpdatingATenantShouldResultIntoTheNewDataAndTheSameOwner() throws Exception {
        // given
        var tenant = save("Club", TenantStatus.ACTIVE);
        var body = """
                {"name": "Sports club", "maxFileSizeBytes": 2048, "ollamaAllowed": true, "note": "Asked for more space", "version": %d}
                """.formatted(tenant.version());

        // when / then
        mockMvc.perform(put("/tenants/{id}", tenant.id()).with(operator())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Sports club"))
                .andExpect(jsonPath("$.data.maxFileSizeBytes").value(2048))
                .andExpect(jsonPath("$.data.ollamaAllowed").value(true))
                .andExpect(jsonPath("$.data.note").value("Asked for more space"))
                .andExpect(jsonPath("$.data.ownerEmail").value("club@example.org"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.audit.version").value(tenant.version() + 1));
    }

    @Test
    void thatUpdatingATenantWithAnOldVersionShouldResultIntoConflict() throws Exception {
        // given
        var tenant = save("Club", TenantStatus.ACTIVE);
        var body = """
                {"name": "Sports club", "maxFileSizeBytes": 2048, "ollamaAllowed": false, "version": %d}
                """.formatted(tenant.version() + 1);

        // when / then
        mockMvc.perform(put("/tenants/{id}", tenant.id()).with(operator())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
    }

    @Test
    void thatUpdatingADeletedTenantShouldResultIntoConflict() throws Exception {
        // given
        var tenant = save("Club", TenantStatus.DELETED);
        var body = """
                {"name": "Sports club", "maxFileSizeBytes": 2048, "ollamaAllowed": false, "version": %d}
                """.formatted(tenant.version());

        // when / then
        mockMvc.perform(put("/tenants/{id}", tenant.id()).with(operator())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
    }

    @ParameterizedTest
    @CsvSource({
        "lock, ACTIVE, LOCKED",
        "unlock, LOCKED, ACTIVE",
        "request-deletion, LOCKED, DELETION_REQUESTED",
        "request-deletion, FAILED, DELETION_REQUESTED",
        "delete-now, DELETION_REQUESTED, DELETING",
        "retry, FAILED, PROVISIONING"
    })
    void thatAnActionInAnAllowedStatusShouldResultIntoTheNextStatus(String action, TenantStatus from, TenantStatus to)
            throws Exception {
        // given
        var tenant = save("Club", from);

        // when / then
        mockMvc.perform(post("/tenants/{id}/" + action, tenant.id()).with(operator()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value(to.name()));
    }

    @ParameterizedTest
    @CsvSource({
        "lock, PROVISIONING",
        "lock, LOCKED",
        "unlock, ACTIVE",
        "unlock, DELETING",
        "request-deletion, PROVISIONING",
        "request-deletion, DELETION_REQUESTED",
        "delete-now, ACTIVE",
        "retry, ACTIVE",
        "retry, DELETED"
    })
    void thatAnActionInAnotherStatusShouldResultIntoConflict(String action, TenantStatus from) throws Exception {
        // given
        var tenant = save("Club", from);

        // when / then
        mockMvc.perform(post("/tenants/{id}/" + action, tenant.id()).with(operator()))
                .andExpect(status().isConflict());
        assertThat(tenantRepository.findById(tenant.id())).get()
                .satisfies(unchanged -> assertThat(unchanged.status()).isEqualTo(from));
    }

    @Test
    void thatRequestingTheDeletionShouldResultIntoADeletionAfterThirtyDays() throws Exception {
        // given
        var tenant = save("Club", TenantStatus.ACTIVE);
        var before = OffsetDateTime.now();

        // when
        var result = mockMvc.perform(post("/tenants/{id}/request-deletion", tenant.id()).with(operator()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DELETION_REQUESTED"))
                .andReturn();

        // then
        var deleteAfter = OffsetDateTime.parse(
                JsonPath.<String>read(result.getResponse().getContentAsString(), "$.data.deleteAfter"));
        assertThat(deleteAfter).isBetween(before.plus(Duration.ofDays(30)), OffsetDateTime.now().plus(Duration.ofDays(30)));
    }

    @Test
    void thatUnlockingARequestedDeletionShouldResultIntoAnActiveTenantWithoutDeadline() throws Exception {
        // given
        var tenant = tenantRepository.save(save("Club", TenantStatus.DELETION_REQUESTED)
                .withDeleteAfter(OffsetDateTime.now().plusDays(30)));

        // when / then
        mockMvc.perform(post("/tenants/{id}/unlock", tenant.id()).with(operator()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.deleteAfter").doesNotExist());
        assertThat(tenantRepository.findById(tenant.id())).get()
                .satisfies(unlocked -> assertThat(unlocked.deleteAfter()).isNull());
    }

    @Test
    void thatAnActionOnAnUnknownTenantShouldResultIntoNotFound() throws Exception {
        // given / when / then
        mockMvc.perform(post("/tenants/{id}/lock", UUID.randomUUID()).with(operator()))
                .andExpect(status().isNotFound());
    }

    @Test
    void thatARequestWithoutTheOperatorRoleShouldResultIntoForbidden() throws Exception {
        // given / when / then
        mockMvc.perform(get("/tenants").with(jwt())).andExpect(status().isForbidden());
    }

    @Test
    void thatARequestForwardedByTraefikFromTheOwnHttpsOriginShouldResultIntoNoCorsRejection() throws Exception {
        // given
        // Behind Traefik the service is called via http, while the browser sends its https origin.
        var request = post("/tenants/{id}/lock", UUID.randomUUID())
                .with(operator())
                .header(HttpHeaders.ORIGIN, "https://admin.andy.internal")
                .header("X-Forwarded-Proto", "https")
                .header("X-Forwarded-Host", "admin.andy.internal");

        // when
        var result = mockMvc.perform(request);

        // then
        result.andExpect(status().isNotFound());
    }
}
