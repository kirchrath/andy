package de.kirchrath.andy.document;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.document.data.entity.DocumentContent;
import de.kirchrath.andy.document.data.repository.DocumentContentRepository;
import de.kirchrath.andy.document.data.repository.DocumentRepository;
import de.kirchrath.andy.document.dto.DocumentFileDto;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class DocumentIntegrationTest {

    private static final String PATH = "/t/{tenantId}/documents";

    @DynamicPropertySource
    static void smallLimit(DynamicPropertyRegistry registry) {
        registry.add("app.document.max-size", () -> "1KB");
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private DocumentRepository repository;

    @Autowired
    private DocumentContentRepository contentRepository;

    private UUID tenantId;
    private UUID userId;

    @BeforeEach
    void createTenant() {
        tenantId = UUID.randomUUID();
        userId = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
    }

    private MockMultipartHttpServletRequestBuilder upload(MockMultipartFile file, UUID owner) {
        return multipart(PATH, tenantId).file(file).param("ownerType", "CONTRACT").param("ownerId", owner.toString());
    }

    @Test
    void thatAFileShouldBeStoredListedDownloadedAndDeleted() throws Exception {
        // given
        var owner = UUID.randomUUID();
        var bytes = "%PDF-1.4 contract".getBytes();

        // when
        var response = mockMvc.perform(member(upload(new MockMultipartFile("file", "dir/Contract 2026.pdf", "application/pdf", bytes), owner)))
                .andExpect(status().isCreated())
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(jsonPath("$.fileName").value("Contract 2026.pdf"))
                .andExpect(jsonPath("$.contentType").value("application/pdf"))
                .andExpect(jsonPath("$.size").value(bytes.length))
                .andExpect(jsonPath("$.ownerType").value("CONTRACT"))
                .andExpect(jsonPath("$.audit.createdBy").value(userId.toString()))
                .andReturn().getResponse().getContentAsString();
        var id = UUID.fromString(response.replaceAll(".*\"id\":\"([^\"]+)\".*", "$1"));
        mockMvc.perform(member(upload(new MockMultipartFile("file", null, null, new byte[] {1}), owner))).andExpect(status().isCreated())
                .andExpect(jsonPath("$.fileName").value("document"))
                .andExpect(jsonPath("$.contentType").value("application/octet-stream"));
        mockMvc.perform(member(upload(new MockMultipartFile("file", "other.pdf", "application/pdf", bytes), UUID.randomUUID())))
                .andExpect(status().isCreated());

        // then
        mockMvc.perform(member(get(PATH, tenantId)).param("ownerType", "CONTRACT").param("ownerId", owner.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].id").value(id.toString()));
        mockMvc.perform(member(get(PATH, tenantId)).param("ownerType", "INVOICE").param("ownerId", owner.toString()))
                .andExpect(jsonPath("$.items.length()").value(0));
        mockMvc.perform(member(get(PATH + "/{id}/content", tenantId, id)))
                .andExpect(status().isOk())
                .andExpect(content().bytes(bytes))
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(header().string("Content-Disposition", containsString("attachment")))
                .andExpect(header().string("Content-Disposition", containsString("Contract 2026.pdf")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
        mockMvc.perform(member(delete(PATH + "/{id}", tenantId, id))).andExpect(status().isNoContent());
        mockMvc.perform(member(get(PATH + "/{id}/content", tenantId, id))).andExpect(status().isNotFound());
        mockMvc.perform(member(delete(PATH + "/{id}", tenantId, id))).andExpect(status().isNotFound());
        assertThat(context.callInTenant(tenantId, () -> contentRepository.count())).isEqualTo(2);
        assertThat(context.callInTenant(tenantId, () -> repository.count())).isEqualTo(2);
    }

    @Test
    void thatAnEmptyFileOrOneOverTheLimitOrAnUnreadableOneOrMissingPartsShouldBeRejected() throws Exception {
        // given
        var owner = UUID.randomUUID();

        // when / then
        mockMvc.perform(member(upload(new MockMultipartFile("file", "a.pdf", "application/pdf", new byte[0]), owner)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(member(upload(new MockMultipartFile("file", "a.pdf", "application/pdf", new byte[1025]), owner)))
                .andExpect(status().isPayloadTooLarge());
        mockMvc.perform(member(upload(new MockMultipartFile("file", "a.pdf", "application/pdf", new byte[1024]), owner)))
                .andExpect(status().isCreated());
        mockMvc.perform(member(upload(new MockMultipartFile("file", "a.pdf", "application/pdf", new byte[] {1}) {
                    @Override
                    public byte[] getBytes() throws IOException {
                        throw new IOException("broken");
                    }
                }, owner))).andExpect(status().isBadRequest());
        mockMvc.perform(member(multipart(PATH, tenantId).param("ownerType", "CONTRACT").param("ownerId", owner.toString())))
                .andExpect(status().isBadRequest());
        mockMvc.perform(member(multipart(PATH, tenantId).file(new MockMultipartFile("file", "a", "text/plain", new byte[] {1}))
                .param("ownerType", "UNKNOWN").param("ownerId", owner.toString()))).andExpect(status().isBadRequest());
        mockMvc.perform(member(get(PATH, tenantId)).param("ownerType", "CONTRACT")).andExpect(status().isBadRequest());
    }

    @Test
    void thatANonMemberShouldSeeNothing() throws Exception {
        // when / then
        mockMvc.perform(get(PATH + "/{id}/content", tenantId, UUID.randomUUID()).with(jwt().jwt(token -> token.subject("x")
                .claim("andy_tenants", List.of())))).andExpect(status().isNotFound());
        mockMvc.perform(get(PATH + "/{id}/content", tenantId, UUID.randomUUID())).andExpect(status().isUnauthorized());
    }

    @Test
    void thatTheDescriptionsOfFilesShouldNotShowTheirContent() {
        // when / then
        assertThat(new DocumentContent(UUID.randomUUID(), "secret".getBytes(), null).toString()).doesNotContain("secret").contains("size=6");
        assertThat(new DocumentFileDto("a.pdf", "application/pdf", "secret".getBytes()).toString()).doesNotContain("secret")
                .contains("a.pdf", "size=6");
    }

    private <B extends AbstractMockHttpServletRequestBuilder<B>> B member(B request) {
        request.with(jwt().jwt(token -> token.subject(userId.toString())
                .claim("andy_tenants", List.of(Map.of("id", tenantId.toString(), "role", "MEMBER")))));
        return request;
    }
}
