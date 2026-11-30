package de.kirchrath.andy.note.inbound;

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

import de.kirchrath.andy.note.config.TestcontainersConfig;
import de.kirchrath.andy.note.data.entity.LifeArea;
import de.kirchrath.andy.note.data.entity.Note;
import de.kirchrath.andy.note.data.entity.NoteTag;
import de.kirchrath.andy.note.data.entity.OriginSource;
import de.kirchrath.andy.note.data.entity.NoteSource;
import de.kirchrath.andy.note.data.entity.NoteStatus;
import de.kirchrath.andy.note.data.repository.CoreNoteProjectionRepository;
import de.kirchrath.andy.note.data.entity.ProjectProjection;
import de.kirchrath.andy.note.data.entity.ProjectStatus;
import de.kirchrath.andy.note.data.repository.NoteRepository;
import de.kirchrath.andy.note.data.repository.NoteTagRepository;
import de.kirchrath.andy.note.data.repository.ProjectProjectionRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class NoteControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private NoteRepository noteRepository;

    @Autowired
    private NoteTagRepository noteTagRepository;

    @Autowired
    private JdbcAggregateTemplate aggregateTemplate;

    @Autowired
    private CoreNoteProjectionRepository projectionRepository;

    @Autowired
    private ProjectProjectionRepository projectProjectionRepository;

    @BeforeEach
    void setUp() {
        noteTagRepository.deleteAll();
        noteRepository.deleteAll();
        projectionRepository.deleteAll();
        projectProjectionRepository.deleteAll();
    }

    @Test
    void thatListingNotesShouldResultIntoTheNewestFirst() throws Exception {
        // given
        var older = save("Owners meeting", NoteStatus.ACTIVE);
        var newer = save("Pumpkin soup", NoteStatus.ARCHIVED);

        // when / then
        mockMvc.perform(get("/notes").param("page", "0").param("size", "10").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(newer.id().toString(), older.id().toString())))
                .andExpect(jsonPath("$.items[0].title").value("Pumpkin soup"))
                .andExpect(jsonPath("$.items[0].area").value("PERSONAL"))
                .andExpect(jsonPath("$.items[0].summary").value("Roof will be renovated in May"))
                .andExpect(jsonPath("$.items[0].status").value("ARCHIVED"))
                .andExpect(jsonPath("$.items[0].edited").value(false))
                .andExpect(jsonPath("$.items[0].createdDate").isNotEmpty())
                .andExpect(jsonPath("$.totalCount").value(2));
    }

    @Test
    void thatListingNotesByStatusShouldResultIntoTheMatchingNotesOnly() throws Exception {
        // given
        var active = save("Owners meeting", NoteStatus.ACTIVE);
        save("Pumpkin soup", NoteStatus.ARCHIVED);

        // when / then
        mockMvc.perform(get("/notes").param("status", "ACTIVE").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(active.id().toString())))
                .andExpect(jsonPath("$.totalCount").value(1));
    }

    @Test
    void thatListingNotesByAreaShouldResultIntoTheNotesOfThisAreaOnly() throws Exception {
        // given
        save("Pumpkin soup", NoteStatus.ACTIVE, LifeArea.PERSONAL);
        var work = save("Team meeting", NoteStatus.ACTIVE, LifeArea.WORK);

        // when / then
        mockMvc.perform(get("/notes").param("area", "WORK").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(work.id().toString())))
                .andExpect(jsonPath("$.items[0].area").value("WORK"))
                .andExpect(jsonPath("$.totalCount").value(1));
    }

    @Test
    void thatListingNotesByStatusAndAreaShouldResultIntoTheNotesMatchingBoth() throws Exception {
        // given
        save("Pumpkin soup", NoteStatus.ARCHIVED, LifeArea.PERSONAL);
        save("Team meeting", NoteStatus.ACTIVE, LifeArea.WORK);
        var archivedWork = save("Old project", NoteStatus.ARCHIVED, LifeArea.WORK);

        // when / then
        mockMvc.perform(get("/notes").param("status", "ARCHIVED").param("area", "WORK").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(archivedWork.id().toString())))
                .andExpect(jsonPath("$.totalCount").value(1));
    }

    @Test
    void thatListingNotesOfSeveralAreasShouldResultIntoTheNotesOfTheseAreas() throws Exception {
        // given
        save("Pumpkin soup", NoteStatus.ACTIVE, LifeArea.PERSONAL);
        save("Team meeting", NoteStatus.ACTIVE, LifeArea.WORK);

        // when / then
        mockMvc.perform(get("/notes").param("area", "PERSONAL", "WORK").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(2));
    }

    @Test
    void thatListingNotesByProjectShouldResultIntoTheNotesOfThisProjectOnly() throws Exception {
        // given
        var projectId = UUID.randomUUID();
        var inProject = save("Owners meeting", NoteStatus.ACTIVE, LifeArea.PERSONAL, projectId);
        var archivedInProject = save("Old minutes", NoteStatus.ARCHIVED, LifeArea.PERSONAL, projectId);
        save("Pumpkin soup", NoteStatus.ACTIVE, LifeArea.PERSONAL, UUID.randomUUID());
        save("Team meeting", NoteStatus.ACTIVE);

        // when / then
        mockMvc.perform(get("/notes").param("project", projectId.toString()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id")
                        .value(contains(archivedInProject.id().toString(), inProject.id().toString())))
                .andExpect(jsonPath("$.items[0].projectId").value(projectId.toString()))
                .andExpect(jsonPath("$.totalCount").value(2));
        mockMvc.perform(get("/notes").param("project", projectId.toString()).param("status", "ACTIVE").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(inProject.id().toString())));
    }

    @Test
    void thatUpdatingANoteWithAnActiveProjectOfTheAreaShouldResultIntoThatProject() throws Exception {
        // given
        var note = save("Owners meeting", NoteStatus.ACTIVE);
        var projectId = project(LifeArea.PERSONAL, ProjectStatus.ACTIVE);

        // when / then
        mockMvc.perform(update(note, projectId, 0))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.projectId").value(projectId.toString()))
                .andExpect(jsonPath("$.data.edited").value(true));
        assertThat(noteRepository.findById(note.id())).get().extracting(Note::projectId).isEqualTo(projectId);
    }

    @Test
    void thatUpdatingANoteWithAnUnknownOrForeignOrInactiveProjectShouldResultIntoABadRequest() throws Exception {
        // given
        var note = save("Owners meeting", NoteStatus.ACTIVE);
        var projects = List.of(
                UUID.randomUUID(),
                project(LifeArea.WORK, ProjectStatus.ACTIVE),
                project(LifeArea.PERSONAL, ProjectStatus.ARCHIVED),
                project(LifeArea.PERSONAL, ProjectStatus.PROPOSED));

        // when / then
        for (var projectId : projects) {
            mockMvc.perform(update(note, projectId, 0)).andExpect(status().isBadRequest());
        }
        assertThat(noteRepository.findById(note.id())).get().extracting(Note::projectId).isNull();
    }

    @Test
    void thatUpdatingANoteKeepsItsProjectEvenIfArchivedAndWithoutProjectIdRemovesIt() throws Exception {
        // given
        var projectId = project(LifeArea.PERSONAL, ProjectStatus.ARCHIVED);
        var note = save("Owners meeting", NoteStatus.ACTIVE, LifeArea.PERSONAL, projectId);

        // when / then
        mockMvc.perform(update(note, projectId, 0))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.projectId").value(projectId.toString()));
        mockMvc.perform(update(note, null, 1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.projectId").doesNotExist());
    }

    private MockHttpServletRequestBuilder update(Note note, UUID projectId, long version) {
        var project = projectId == null ? "" : ", \"projectId\": \"" + projectId + "\"";
        return put("/notes/{id}", note.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\": \"Owners meeting\", \"summary\": \"Roof\", \"version\": " + version + project + "}");
    }

    private UUID project(LifeArea area, ProjectStatus status) {
        var projectId = UUID.randomUUID();
        projectProjectionRepository.save(new ProjectProjection(null, projectId, 0, area, status));
        return projectId;
    }

    private Note save(String title, NoteStatus status, LifeArea area) {
        return save(title, status, area, null);
    }

    @Test
    void thatListingNotesWithAnUnknownAreaShouldResultIntoABadRequest() throws Exception {
        // when / then
        mockMvc.perform(get("/notes").param("area", "UNKNOWN").with(jwt())).andExpect(status().isBadRequest());
    }

    @Test
    void thatListingNotesWithoutTokenShouldResultIntoUnauthorized() throws Exception {
        // when / then
        mockMvc.perform(get("/notes")).andExpect(status().isUnauthorized());
    }

    @Test
    void thatGettingANoteShouldResultIntoItsDataAndAudit() throws Exception {
        // given
        var note = save("Owners meeting", NoteStatus.ACTIVE);

        // when / then
        mockMvc.perform(get("/notes/{id}", note.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Owners meeting"))
                .andExpect(jsonPath("$.data.summary").value("Roof will be renovated in May"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.archivedDate").doesNotExist())
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(jsonPath("$.data.source").value("CORE"))
                .andExpect(jsonPath("$.data.sourceId").value(note.sourceId().toString()))
                .andExpect(jsonPath("$.data.area").value("PERSONAL"))
                .andExpect(jsonPath("$.data.edited").value(false))
                .andExpect(jsonPath("$.audit.version").value(0));
    }

    @Test
    void thatGettingAnUnknownNoteShouldResultIntoNotFound() throws Exception {
        // when / then
        mockMvc.perform(get("/notes/{id}", UUID.randomUUID()).with(jwt())).andExpect(status().isNotFound());
    }

    @Test
    void thatUpdatingANoteShouldResultIntoAnEditedNote() throws Exception {
        // given
        var note = save("Owners meeting", NoteStatus.ACTIVE);

        // when / then
        mockMvc.perform(put("/notes/{id}", note.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"title": "Owners meeting 2026", "summary": "Next meeting in October", "version": 0}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Owners meeting 2026"))
                .andExpect(jsonPath("$.data.summary").value("Next meeting in October"))
                .andExpect(jsonPath("$.data.edited").value(true))
                .andExpect(jsonPath("$.audit.version").value(1));
        assertThat(noteRepository.findById(note.id())).get().extracting(Note::title).isEqualTo("Owners meeting 2026");
    }

    @Test
    void thatUpdatingANoteWithAnotherAreaShouldResultIntoTheUnchangedArea() throws Exception {
        // given
        var note = save("Owners meeting", NoteStatus.ACTIVE);

        // when / then
        mockMvc.perform(put("/notes/{id}", note.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"title": "Owners meeting", "summary": "Roof", "area": "WORK", "version": 0}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.area").value("PERSONAL"));
        assertThat(noteRepository.findById(note.id())).get().extracting(Note::area).isEqualTo(LifeArea.PERSONAL);
    }

    @Test
    void thatUpdatingANoteInAnOutdatedVersionShouldResultIntoAConflict() throws Exception {
        // given
        var note = save("Owners meeting", NoteStatus.ACTIVE);

        // when / then
        mockMvc.perform(put("/notes/{id}", note.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"title": "Owners meeting 2026", "summary": "Next meeting in October", "version": 3}
                        """))
                .andExpect(status().isConflict());
    }

    @Test
    void thatUpdatingANoteWithoutSummaryShouldResultIntoABadRequest() throws Exception {
        // given
        var note = save("Owners meeting", NoteStatus.ACTIVE);

        // when / then
        mockMvc.perform(put("/notes/{id}", note.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"title": "Owners meeting", "summary": " ", "version": 0}
                        """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void thatArchivingAnActiveNoteShouldResultIntoAnArchivedNoteWithDate() throws Exception {
        // given
        var note = save("Owners meeting", NoteStatus.ACTIVE);

        // when / then
        mockMvc.perform(post("/notes/{id}/archive", note.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ARCHIVED"))
                .andExpect(jsonPath("$.data.archivedDate").isNotEmpty())
                .andExpect(jsonPath("$.data.edited").value(true))
                .andExpect(jsonPath("$.audit.version").value(1));
    }

    @Test
    void thatArchivingAnArchivedNoteShouldResultIntoAnUnchangedNote() throws Exception {
        // given
        var note = save("Owners meeting", NoteStatus.ARCHIVED);

        // when / then
        mockMvc.perform(post("/notes/{id}/archive", note.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.audit.version").value(0));
    }

    @Test
    void thatRestoringAnArchivedNoteShouldResultIntoAnActiveNoteWithoutDate() throws Exception {
        // given
        var note = save("Owners meeting", NoteStatus.ARCHIVED);

        // when / then
        mockMvc.perform(post("/notes/{id}/restore", note.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.archivedDate").doesNotExist())
                .andExpect(jsonPath("$.audit.version").value(1));
    }

    @Test
    void thatRestoringAnActiveNoteShouldResultIntoAnUnchangedNote() throws Exception {
        // given
        var note = save("Owners meeting", NoteStatus.ACTIVE);

        // when / then
        mockMvc.perform(post("/notes/{id}/restore", note.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.audit.version").value(0));
    }

    private Note save(String title, NoteStatus status) {
        return save(title, status, LifeArea.PERSONAL);
    }

    private Note save(String title, NoteStatus status, LifeArea area, UUID projectId) {
        return noteRepository.save(Note.builder()
                .projectId(projectId)
                .source(NoteSource.CORE)
                .sourceId(UUID.randomUUID())
                .area(area)
                .title(title)
                .summary("Roof will be renovated in May")
                .status(status)
                .edited(false)
                .build());
    }

    @Test
    void thatGettingNoteWithOriginShouldResultIntoItsOrigin() throws Exception {
        // given
        var saved = save("Owners meeting", NoteStatus.ACTIVE, LifeArea.PERSONAL, null);
        var withOrigin = noteRepository.save(saved.toBuilder()
                .originSource(OriginSource.MAIL)
                .originFrom("Power company <billing@power.test>")
                .originSubject("Invoice 4711")
                .build());
        var withoutOrigin = save("Owners meeting", NoteStatus.ACTIVE, LifeArea.PERSONAL, null);

        // when / then
        mockMvc.perform(get("/notes/{id}", withOrigin.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.origin.source").value("MAIL"))
                .andExpect(jsonPath("$.data.origin.from").value("Power company <billing@power.test>"))
                .andExpect(jsonPath("$.data.origin.subject").value("Invoice 4711"));
        mockMvc.perform(get("/notes/{id}", withoutOrigin.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.origin").doesNotExist());
    }

    @Test
    void thatARequestForwardedByTraefikFromTheOwnHttpsOriginShouldResultIntoNoCorsRejection() throws Exception {
        // given
        // Behind Traefik the service is called via http, while the browser sends its https origin.
        var request = post("/notes/{id}/archive", UUID.randomUUID())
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
    void thatListingNotesByTagShouldResultIntoTheNotesWithThisTagOnly() throws Exception {
        // given
        var tagged = save("Tagged", NoteStatus.ACTIVE);
        tag(tagged, "tax", "home");
        var other = save("Tagged", NoteStatus.ACTIVE);
        tag(other, "home");
        save("Tagged", NoteStatus.ACTIVE);

        // when / then
        mockMvc.perform(get("/notes").param("tag", " #Tax ").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(tagged.id().toString())))
                .andExpect(jsonPath("$.items[0].tags").value(contains("home", "tax")))
                .andExpect(jsonPath("$.totalCount").value(1));
        mockMvc.perform(get("/notes").param("tag", "home").with(jwt()))
                .andExpect(jsonPath("$.totalCount").value(2));
    }

    @Test
    void thatListingNotesByAnUnknownTagShouldResultIntoAnEmptyList() throws Exception {
        // given
        tag(save("Tagged", NoteStatus.ACTIVE), "tax");

        // when / then
        mockMvc.perform(get("/notes").param("tag", "unknown").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.totalPages").value(0))
                .andExpect(jsonPath("$.totalCount").value(0));
        mockMvc.perform(get("/notes").param("tag", "###").with(jwt()))
                .andExpect(jsonPath("$.totalCount").value(0));
    }

    @Test
    void thatListingNotesWithoutTagsShouldResultIntoEmptyTagLists() throws Exception {
        // given
        save("Tagged", NoteStatus.ACTIVE);

        // when / then
        mockMvc.perform(get("/notes").with(jwt()))
                .andExpect(jsonPath("$.items[0].tags").isEmpty())
                .andExpect(content().string(not(containsString(":null"))));
    }

    @Test
    void thatListingTheTagsShouldResultIntoTheSortedTagsOfTheShownAreas() throws Exception {
        // given
        tag(save("Personal", NoteStatus.ACTIVE, LifeArea.PERSONAL), "home", "garden");
        tag(save("Work", NoteStatus.ACTIVE, LifeArea.WORK), "tax", "home");

        // when / then
        mockMvc.perform(get("/notes/tags").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(contains("garden", "home", "tax")));
        mockMvc.perform(get("/notes/tags").param("area", "WORK").with(jwt()))
                .andExpect(jsonPath("$").value(contains("home", "tax")));
    }

    @Test
    void thatUpdatingTheTagsOfNoteShouldResultIntoTheNormalizedTags() throws Exception {
        // given
        var note = save("Tagged", NoteStatus.ACTIVE);
        tag(note, "old");

        // when / then
        mockMvc.perform(put("/notes/{id}", note.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON).content(
                        """
                        {"title": "Owners meeting", "summary": "Roof", "version": 0, "tags": [" #Tax ", "TAX", "Home Office", ""]}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tags").value(contains("home office", "tax")));
        assertThat(noteTagRepository.findByNoteId(note.id())).extracting(tag -> tag.tag())
                .containsExactlyInAnyOrder("tax", "home office");
    }

    @Test
    void thatUpdatingNoteWithoutTagsShouldResultIntoNoTags() throws Exception {
        // given
        var note = save("Tagged", NoteStatus.ACTIVE);
        tag(note, "old");

        // when / then
        mockMvc.perform(put("/notes/{id}", note.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON).content(
                        """
                        {"title": "Owners meeting", "summary": "Roof", "version": 0}
                        """))
                .andExpect(jsonPath("$.data.tags").isEmpty());
        assertThat(noteTagRepository.findByNoteId(note.id())).isEmpty();
    }

    @Test
    void thatChangingTheStatusOfNoteShouldKeepItsTags() throws Exception {
        // given
        var note = save("Tagged", NoteStatus.ACTIVE);
        tag(note, "tax");

        // when / then
        mockMvc.perform(post("/notes/{id}/archive", note.id()).with(jwt()))
                .andExpect(jsonPath("$.data.tags").value(contains("tax")));
        mockMvc.perform(get("/notes/{id}", note.id()).with(jwt()))
                .andExpect(jsonPath("$.data.tags").value(contains("tax")));
    }

    private void tag(Note note, String... tags) {
        for (var tag : tags) {
            aggregateTemplate.insert(new NoteTag(null, note.id(), tag));
        }
    }
}
