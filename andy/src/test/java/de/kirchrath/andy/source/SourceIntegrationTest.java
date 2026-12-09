package de.kirchrath.andy.source;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.api.TenantEncryption;
import de.kirchrath.andy.source.data.entity.Source;
import de.kirchrath.andy.source.data.repository.SourceRepository;
import de.kirchrath.andy.source.exception.SourceFetchException;
import de.kirchrath.andy.source.outbound.CaldavClient;
import de.kirchrath.andy.source.outbound.GitRepositories;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class SourceIntegrationTest {

    private static final String PATH = "/t/{tenantId}/sources";
    private static final String CREATE = """
            {"type": "MAIL_IMAP", "name": " Private ", "host": " 93.184.216.34 ", "username": " me ",
             "password": "secret", "since": "2026-11-08"}""";

    private static final String CALENDAR = """
            {"type": "CALENDAR_CALDAV", "name": " Calendar ", "url": " https://93.184.216.34/dav/calendar/ ",
             "username": "me", "password": "secret", "since": "2026-11-08"}""";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private SourceRepository repository;

    @Autowired
    private TenantEncryption encryption;

    @MockitoBean
    private CaldavClient caldavClient;

    @MockitoBean
    private GitRepositories gitRepositories;

    private UUID tenantId;
    private String user;

    @BeforeEach
    void createTenant() {
        tenantId = UUID.randomUUID();
        user = UUID.randomUUID().toString();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
    }

    @Test
    void thatCreatingASourceShouldResultIntoDefaultsAnEncryptedPasswordAndTheMemberAsOwner() throws Exception {
        // when
        var id = create(user, CREATE);

        // then
        var stored = context.callInTenant(tenantId, () -> repository.findById(id)).orElseThrow();
        assertThat(stored).extracting(Source::owner, Source::name, Source::host, Source::port, Source::username,
                Source::mailbox).containsExactly(user, "Private", "93.184.216.34", 993, "me", "INBOX");
        assertThat(stored.password()).isNotEqualTo("secret");
        assertThat(context.callInTenant(tenantId, () -> encryption.decrypt(stored.password()))).isEqualTo("secret");
        assertThat(stored.toString()).doesNotContain("secret").doesNotContain("93.184");
        mockMvc.perform(member(user, get(PATH + "/{id}", tenantId, id)))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(content().string(not(containsString("secret"))))
                .andExpect(jsonPath("$.passwordSet").value(true))
                .andExpect(jsonPath("$.since").value("2026-11-08"))
                .andExpect(jsonPath("$.audit.createdBy").value(user));
    }

    @Test
    void thatExclusionsShouldBeCleanedKeptForMailSourcesOnlyAndShownWithTheSkippedCount() throws Exception {
        // given
        var mail = """
                {"type": "MAIL_IMAP", "name": "Mails", "host": "93.184.216.34", "username": "me", "password": "x",
                 "since": "2026-11-08", "excludedSenders": [" News@Shop.de ", "news@shop.de", " "],
                 "excludedSubjects": ["Sale"], "excludedTexts": []}""";

        // when
        var id = create(user, mail);

        // then
        mockMvc.perform(member(user, get(PATH + "/{id}", tenantId, id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.excludedSenders[0]").value("News@Shop.de"))
                .andExpect(jsonPath("$.excludedSenders.length()").value(1))
                .andExpect(jsonPath("$.excludedSubjects[0]").value("Sale"))
                .andExpect(jsonPath("$.excludedTexts.length()").value(0))
                .andExpect(jsonPath("$.skippedMails").value(0));
        var calendar = create(user, """
                {"type": "CALENDAR_CALDAV", "name": "Calendar", "url": "https://93.184.216.34/dav/", "username": "me",
                 "password": "x", "since": "2026-11-08", "excludedSenders": ["a"]}""");
        mockMvc.perform(member(user, get(PATH + "/{id}", tenantId, calendar)))
                .andExpect(jsonPath("$.excludedSenders.length()").value(0));
    }

    @Test
    void thatAnInvalidSourceOrAHostThatIsNotPublicShouldResultIntoBadRequest() throws Exception {
        // when / then
        for (var body : List.of("""
                {"type": "MAIL_IMAP", "name": " ", "host": "93.184.216.34", "username": "me", "password": "x",
                 "since": "2026-11-08"}""", """
                {"type": "MAIL_IMAP", "name": "a", "host": "93.184.216.34", "username": "me", "password": "x",
                 "port": 0, "since": "2026-11-08"}""", """
                {"type": "MAIL_IMAP", "name": "a", "host": "10.0.0.7", "username": "me", "password": "x",
                 "since": "2026-11-08"}""", """
                {"type": "MAIL_IMAP", "name": "a", "host": "unknown.invalid", "username": "me", "password": "x",
                 "since": "2026-11-08"}""")) {
            mockMvc.perform(member(user, post(PATH, tenantId)).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void thatListingShouldResultIntoTheSourcesOfTheMemberByNameAndNobodyElsesCanBeSeenOrChanged() throws Exception {
        // given
        var mine = create(user, CREATE);
        create(user, CREATE.replace(" Private ", "Another"));
        var other = UUID.randomUUID().toString();
        create(other, CREATE);

        // when / then
        mockMvc.perform(member(user, get(PATH, tenantId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].name").value("Another"))
                .andExpect(jsonPath("$.items[1].id").value(mine.toString()));
        mockMvc.perform(member(other, get(PATH + "/{id}", tenantId, mine))).andExpect(status().isNotFound());
        mockMvc.perform(member(other, put(PATH + "/{id}", tenantId, mine)).contentType(MediaType.APPLICATION_JSON)
                .content(update(0, "x"))).andExpect(status().isNotFound());
        mockMvc.perform(member(other, delete(PATH + "/{id}", tenantId, mine))).andExpect(status().isNotFound());
    }

    @Test
    void thatUpdatingShouldKeepThePasswordWithoutANewOneAndRejectAnOldVersionAndAPrivateHost() throws Exception {
        // given
        var id = create(user, CREATE);
        var before = context.callInTenant(tenantId, () -> repository.findById(id)).orElseThrow().password();

        // when / then
        mockMvc.perform(member(user, put(PATH + "/{id}", tenantId, id)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "New", "host": "93.184.216.34", "username": "you", "port": 143,
                                 "mailbox": " Archive ", "version": 0}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("New"))
                .andExpect(jsonPath("$.port").value(143))
                .andExpect(jsonPath("$.mailbox").value("Archive"))
                .andExpect(jsonPath("$.audit.version").value(1));
        assertThat(context.callInTenant(tenantId, () -> repository.findById(id)).orElseThrow().password())
                .isEqualTo(before);
        mockMvc.perform(member(user, put(PATH + "/{id}", tenantId, id)).contentType(MediaType.APPLICATION_JSON)
                .content(update(1, " ").replace("\"version\"", "\"mailbox\": \" \", \"version\"")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mailbox").value("INBOX"));
        assertThat(context.callInTenant(tenantId, () -> repository.findById(id)).orElseThrow().password())
                .isEqualTo(before);
        mockMvc.perform(member(user, put(PATH + "/{id}", tenantId, id)).contentType(MediaType.APPLICATION_JSON)
                .content(update(2, "changed"))).andExpect(status().isOk());
        assertThat(context.callInTenant(tenantId, () -> repository.findById(id)).orElseThrow().password())
                .isNotEqualTo(before);
        mockMvc.perform(member(user, put(PATH + "/{id}", tenantId, id)).contentType(MediaType.APPLICATION_JSON)
                .content(update(0, "x"))).andExpect(status().isConflict());
        mockMvc.perform(member(user, put(PATH + "/{id}", tenantId, id)).contentType(MediaType.APPLICATION_JSON)
                .content(update(3, "x").replace("93.184.216.34", "10.0.0.7"))).andExpect(status().isBadRequest());
    }

    @Test
    void thatDeletingShouldResultIntoNoSourceAndAnUnknownOneIntoNotFound() throws Exception {
        // given
        var id = create(user, CREATE);

        // when / then
        mockMvc.perform(member(user, delete(PATH + "/{id}", tenantId, id))).andExpect(status().isNoContent());
        mockMvc.perform(member(user, get(PATH + "/{id}", tenantId, id))).andExpect(status().isNotFound());
        mockMvc.perform(member(user, delete(PATH + "/{id}", tenantId, id))).andExpect(status().isNotFound());
    }

    @Test
    void thatACalendarSourceShouldKeepItsAddressAndNoMailSettings() throws Exception {
        // when
        var id = create(user, CALENDAR);

        // then
        var stored = context.callInTenant(tenantId, () -> repository.findById(id)).orElseThrow();
        assertThat(stored).extracting(Source::url, Source::host, Source::port, Source::mailbox)
                .containsExactly("https://93.184.216.34/dav/calendar/", null, null, null);
        mockMvc.perform(member(user, get(PATH + "/{id}", tenantId, id)))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(jsonPath("$.url").value("https://93.184.216.34/dav/calendar/"))
                .andExpect(jsonPath("$.host").doesNotExist())
                .andExpect(jsonPath("$.port").doesNotExist());
        mockMvc.perform(member(user, put(PATH + "/{id}", tenantId, id)).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name": "Moved", "url": "https://93.184.216.34/other/", "host": "ignored.example", "username": "me",
                         "version": 0}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.url").value("https://93.184.216.34/other/"))
                .andExpect(jsonPath("$.host").doesNotExist());
    }

    @Test
    void thatACalendarSourceWithoutAnHttpsAddressOnAPublicHostShouldResultIntoBadRequest() throws Exception {
        // when / then
        for (var url : List.of("", "\"url\": \"http://93.184.216.34/cal/\",", "\"url\": \"https://me@93.184.216.34/cal/\",",
                "\"url\": \"https://10.0.0.7/cal/\",", "\"url\": \"not a url\",", "\"url\": \" \",", "\"url\": \"https:///cal\",")) {
            mockMvc.perform(member(user, post(PATH, tenantId)).contentType(MediaType.APPLICATION_JSON)
                            .content(("""
                                    {"type": "CALENDAR_CALDAV", "name": "Calendar", %s "username": "me", "password": "x",
                                     "since": "2026-11-08"}""").formatted(url)))
                    .andExpect(status().isBadRequest());
        }
        mockMvc.perform(member(user, post(PATH, tenantId)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type": "MAIL_IMAP", "name": "Mails", "username": "me", "password": "x", "since": "2026-11-08"}"""))
                .andExpect(status().isBadRequest());
    }

    @Test
    void thatARepositorySourceShouldKeepOnlyItsAddressAndBeTestedByReadingTheDefaultBranch() throws Exception {
        // given
        var id = create(user, """
                {"type": "MARKDOWN_GIT", "name": "Notes", "url": " https://93.184.216.34/me/notes.git ", "host": "x",
                 "port": 1, "mailbox": "y", "username": "me", "password": "token", "since": "2026-11-08"}""");

        // when / then
        mockMvc.perform(member(user, get(PATH, tenantId)))
                .andExpect(jsonPath("$.items[0].url").value("https://93.184.216.34/me/notes.git"))
                .andExpect(jsonPath("$.items[0].host").doesNotExist());
        mockMvc.perform(member(user, post(PATH + "/{id}/test", tenantId, id)))
                .andExpect(jsonPath("$.success").value(true));
        when(gitRepositories.head(any(), any(), any())).thenThrow(new SourceFetchException("no", true));
        mockMvc.perform(member(user, post(PATH + "/{id}/test", tenantId, id)))
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void thatTestingACalendarSourceShouldResultIntoSuccessOrTheReasonOfTheFailure() throws Exception {
        // given
        var id = create(user, CALENDAR);

        // when / then
        mockMvc.perform(member(user, post(PATH + "/{id}/test", tenantId, id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
        doThrow(new SourceFetchException("The server of Calendar answered with status 401", true))
                .when(caldavClient).check(any());
        mockMvc.perform(member(user, post(PATH + "/{id}/test", tenantId, id)))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("The server of Calendar answered with status 401"));
    }

    private static String update(int version, String password) {
        return """
                {"name": "New", "host": "93.184.216.34", "username": "you", "password": "%s", "version": %d}"""
                .formatted(password, version);
    }

    private UUID create(String member, String body) throws Exception {
        var response = mockMvc.perform(member(member, post(PATH, tenantId))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(response.replaceAll(".*\"id\":\"([^\"]+)\".*", "$1"));
    }

    private MockHttpServletRequestBuilder member(String sub, MockHttpServletRequestBuilder request) {
        return request.with(jwt().jwt(token -> token.subject(sub)
                .claim("andy_tenants", List.of(Map.of("id", tenantId.toString(), "role", "MEMBER")))));
    }
}
