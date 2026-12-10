package de.kirchrath.andy.note;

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
import de.kirchrath.andy.note.api.NoteEventDto;
import de.kirchrath.andy.note.api.NoteSourceDto;
import de.kirchrath.andy.note.api.NoteStatusDto;
import de.kirchrath.andy.note.data.entity.Note;
import de.kirchrath.andy.note.data.entity.NoteSource;
import de.kirchrath.andy.note.data.entity.NoteStatus;
import de.kirchrath.andy.note.data.repository.NoteRepository;
import de.kirchrath.andy.note.dto.NoteChangedDto;
import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.api.Push;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class NoteIntegrationTest {

    private static final String TOPIC = "andy_note_note";
    private static final String PATH = "/t/{tenantId}/notes";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private NoteRepository noteRepository;

    @Autowired
    private de.kirchrath.andy.note.services.NoteTags noteTags;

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
    void thatListingNotesShouldResultIntoTheNewestFirstWithoutNullsAndFilterByStatusAndPage() throws Exception {
        // given
        var oldest = save(note("Oldest").build());
        var archived = save(note("Archived").status(NoteStatus.ARCHIVED).archivedDate(OffsetDateTime.now()).build());
        var newest = save(note("Newest").build());

        // when / then
        mockMvc.perform(member(get(PATH, tenantId)))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(jsonPath("$.totalCount").value(3))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.items[0].id").value(newest.id().toString()))
                .andExpect(jsonPath("$.items[0].summary").value("Summary"))
                .andExpect(jsonPath("$.items[0].status").value("ACTIVE"))
                .andExpect(jsonPath("$.items[0].edited").value(false))
                .andExpect(jsonPath("$.items[2].id").value(oldest.id().toString()));
        mockMvc.perform(member(get(PATH, tenantId)).param("status", "ARCHIVED"))
                .andExpect(jsonPath("$.totalCount").value(1))
                .andExpect(jsonPath("$.items[0].id").value(archived.id().toString()));
        mockMvc.perform(member(get(PATH, tenantId)).param("size", "2").param("page", "1"))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.totalPages").value(2));
        mockMvc.perform(member(get(PATH, tenantId)).param("status", "UNKNOWN")).andExpect(status().isBadRequest());
    }

    @Test
    void thatGettingANoteShouldResultIntoItsDataWithSourceOriginAndAudit() throws Exception {
        // given
        var sourceId = UUID.randomUUID();
        var note = save(note("Trip").sourceId(sourceId).originFrom("anna@example.org").originSubject("Trip").build());
        var plain = save(note("Plain").build());

        // when / then
        mockMvc.perform(member(get(PATH + "/{id}", tenantId, note.id())))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(jsonPath("$.data.title").value("Trip"))
                .andExpect(jsonPath("$.data.summary").value("Summary"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.source").value("MANUAL"))
                .andExpect(jsonPath("$.data.sourceId").value(sourceId.toString()))
                .andExpect(jsonPath("$.data.origin.from").value("anna@example.org"))
                .andExpect(jsonPath("$.data.origin.subject").value("Trip"))
                .andExpect(jsonPath("$.data.edited").value(false))
                .andExpect(jsonPath("$.audit.createdBy").value("system"))
                .andExpect(jsonPath("$.audit.version").value(0));
        mockMvc.perform(member(get(PATH + "/{id}", tenantId, plain.id())))
                .andExpect(jsonPath("$.data.origin").doesNotExist());
    }

    @Test
    void thatAnUnknownNoteShouldResultIntoNotFound() throws Exception {
        // given
        var unknown = UUID.randomUUID();

        // when / then
        mockMvc.perform(member(get(PATH + "/{id}", tenantId, unknown))).andExpect(status().isNotFound());
        mockMvc.perform(member(post(PATH + "/{id}/archive", tenantId, unknown))).andExpect(status().isNotFound());
    }

    @Test
    void thatUpdatingANoteShouldResultIntoAnEditedNoteAnEventAndASignal() throws Exception {
        // given
        var note = save(note("Old").build());

        // when
        mockMvc.perform(member(put(PATH + "/{id}", tenantId, note.id()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "New", "summary": "Better summary", "version": 0}"""))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(jsonPath("$.data.title").value("New"))
                .andExpect(jsonPath("$.data.summary").value("Better summary"))
                .andExpect(jsonPath("$.data.edited").value(true))
                .andExpect(jsonPath("$.audit.lastModifiedBy").value(userId.toString()))
                .andExpect(jsonPath("$.audit.version").value(1));

        // then
        var event = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publish(eq(TOPIC), eq(note.id()), event.capture());
        assertThat(event.getValue()).isInstanceOfSatisfying(NoteEventDto.class, published -> {
            assertThat(published.id()).isEqualTo(note.id());
            assertThat(published.data().title()).isEqualTo("New");
            assertThat(published.data().source()).isEqualTo(NoteSourceDto.MANUAL);
            assertThat(published.data().status()).isEqualTo(NoteStatusDto.ACTIVE);
            assertThat(published.data().origin()).isNull();
        });
        verify(push).toTenant("notes", new NoteChangedDto(note.id()));
    }

    @Test
    void thatUpdatingAnOutdatedVersionShouldResultIntoConflictAndNoEvent() throws Exception {
        // given
        var note = save(note("Old").build());

        // when / then
        mockMvc.perform(member(put(PATH + "/{id}", tenantId, note.id()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "New", "summary": "Text", "version": 7}"""))
                .andExpect(status().isConflict());
        verify(eventPublisher, never()).publish(any(), any(), any());
        verify(push, never()).toTenant(any(), any());
    }

    @Test
    void thatAnInvalidUpdateShouldResultIntoBadRequest() throws Exception {
        // given
        var note = save(note("Old").build());

        // when / then
        for (var body : List.of(
                """
                {"title": " ", "summary": "Text", "version": 0}""",
                """
                {"title": "New", "summary": " ", "version": 0}""",
                """
                {"title": "New", "summary": "Text"}""")) {
            mockMvc.perform(member(put(PATH + "/{id}", tenantId, note.id()))
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void thatArchivingAndRestoringANoteShouldResultIntoTheStatusOnceAndNoChangeWhenRepeated() throws Exception {
        // given
        var note = save(note("Trip").build());

        // when / then
        mockMvc.perform(member(post(PATH + "/{id}/archive", tenantId, note.id())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ARCHIVED"))
                .andExpect(jsonPath("$.data.archivedDate").exists())
                .andExpect(jsonPath("$.data.edited").value(true));
        mockMvc.perform(member(post(PATH + "/{id}/archive", tenantId, note.id())))
                .andExpect(jsonPath("$.audit.version").value(1));
        mockMvc.perform(member(post(PATH + "/{id}/restore", tenantId, note.id())))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.archivedDate").doesNotExist());
        mockMvc.perform(member(post(PATH + "/{id}/restore", tenantId, note.id())))
                .andExpect(jsonPath("$.audit.version").value(2));
        verify(push, times(2)).toTenant("notes", new NoteChangedDto(note.id()));
    }

    @Test
    void thatTheNotesOfAnotherTenantShouldResultIntoNotFound() throws Exception {
        // given
        var note = save(note("Secret").build());
        var otherTenant = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(otherTenant, "Club"));
        var memberOfOther = jwt().jwt(token -> token.subject(userId.toString())
                .claim("andy_tenants", List.of(Map.of("id", otherTenant.toString(), "role", "OWNER"))));

        // when / then
        mockMvc.perform(get(PATH + "/{id}", tenantId, note.id()).with(memberOfOther)).andExpect(status().isNotFound());
        mockMvc.perform(get(PATH + "/{id}", otherTenant, note.id()).with(memberOfOther)).andExpect(status().isNotFound());
        mockMvc.perform(get(PATH, otherTenant).with(memberOfOther)).andExpect(jsonPath("$.totalCount").value(0));
    }

    @Test
    void thatARequestForwardedByTraefikFromTheOwnHttpsOriginShouldResultIntoNoCorsRejection() throws Exception {
        // given
        var note = save(note("Old").build());

        // when / then
        mockMvc.perform(member(post(PATH + "/{id}/archive", tenantId, note.id()))
                        .header(HttpHeaders.ORIGIN, "https://andy.internal")
                        .header("X-Forwarded-Proto", "https")
                        .header("X-Forwarded-Host", "andy.internal")
                        .header("X-Forwarded-Port", "443"))
                .andExpect(status().isOk());
    }

    @Test
    void thatTagsOfAnUpdateShouldBeNormalizedStoredReturnedAndPublished() throws Exception {
        // given
        var note = save(note("Trip").build());

        // when
        mockMvc.perform(member(put(PATH + "/{id}", tenantId, note.id()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Trip", "summary": "Ideas", "tags": [" Travel ", "#ideas", "travel", " "],
                                 "version": 0}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tags[0]").value("ideas"))
                .andExpect(jsonPath("$.data.tags[1]").value("travel"))
                .andExpect(jsonPath("$.data.tags.length()").value(2));

        // then
        var event = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publish(eq(TOPIC), eq(note.id()), event.capture());
        assertThat(((NoteEventDto) event.getValue()).data().tags()).containsExactly("ideas", "travel");
        mockMvc.perform(member(get(PATH + "/{id}", tenantId, note.id())))
                .andExpect(jsonPath("$.data.tags.length()").value(2));
        mockMvc.perform(member(put(PATH + "/{id}", tenantId, note.id()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Trip", "summary": "Ideas", "version": 1}"""))
                .andExpect(jsonPath("$.data.tags.length()").value(0));
    }

    @Test
    void thatListingByTagShouldResultIntoOnlyTheNotesWithTheTagAndTheTagsShouldBeListed() throws Exception {
        // given
        var trip = save(note("Trip").build());
        var archived = save(note("Archived").status(NoteStatus.ARCHIVED).build());
        var other = save(note("Other").build());
        tagsOf(trip, "travel", "ideas");
        tagsOf(archived, "travel");
        tagsOf(other, "home");

        // when / then
        mockMvc.perform(member(get(PATH, tenantId)).param("tag", " #Travel "))
                .andExpect(jsonPath("$.totalCount").value(2))
                .andExpect(jsonPath("$.items[0].tags").isArray());
        mockMvc.perform(member(get(PATH, tenantId)).param("tag", "travel").param("status", "ARCHIVED"))
                .andExpect(jsonPath("$.totalCount").value(1))
                .andExpect(jsonPath("$.items[0].id").value(archived.id().toString()));
        mockMvc.perform(member(get(PATH, tenantId)).param("tag", "unknown"))
                .andExpect(jsonPath("$.totalCount").value(0))
                .andExpect(jsonPath("$.items.length()").value(0));
        mockMvc.perform(member(get(PATH, tenantId)).param("tag", " "))
                .andExpect(jsonPath("$.totalCount").value(0));
        mockMvc.perform(member(get(PATH + "/tags", tenantId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0]").value("home"))
                .andExpect(jsonPath("$[1]").value("ideas"))
                .andExpect(jsonPath("$[2]").value("travel"))
                .andExpect(jsonPath("$.length()").value(3));
    }

    private void tagsOf(Note note, String... tags) {
        context.runInTenant(tenantId,
                () -> transactionTemplate.executeWithoutResult(status -> noteTags.replace(note, List.of(tags))));
    }

    private Note.NoteBuilder note(String title) {
        return Note.builder()
                .source(NoteSource.MANUAL)
                .title(title)
                .summary("Summary")
                .status(NoteStatus.ACTIVE)
                .edited(false);
    }

    private Note save(Note note) {
        return context.callInTenant(tenantId, () -> noteRepository.save(note));
    }

    private MockHttpServletRequestBuilder member(MockHttpServletRequestBuilder request) {
        return request.with(jwt().jwt(token -> token.subject(userId.toString())
                .claim("andy_tenants", List.of(Map.of("id", tenantId.toString(), "role", "MEMBER")))));
    }
}
