package de.kirchrath.andy.project.inbound;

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

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import de.kirchrath.andy.project.config.TestcontainersConfig;
import de.kirchrath.andy.project.data.entity.LifeArea;
import de.kirchrath.andy.project.data.entity.Project;
import de.kirchrath.andy.project.data.entity.ProjectStatus;
import de.kirchrath.andy.project.data.repository.ProjectRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class ProjectControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProjectRepository projectRepository;

    @BeforeEach
    void setUp() {
        projectRepository.deleteAll();
    }

    @Test
    void thatListingProjectsShouldResultIntoTheNewestFirst() throws Exception {
        // given
        var older = save("Move to Cologne", ProjectStatus.ACTIVE, LifeArea.PERSONAL);
        var newer = save("Website relaunch", ProjectStatus.ARCHIVED, LifeArea.WORK);

        // when / then
        mockMvc.perform(get("/projects").param("page", "0").param("size", "10").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(newer.id().toString(), older.id().toString())))
                .andExpect(jsonPath("$.items[0].name").value("Website relaunch"))
                .andExpect(jsonPath("$.items[0].description").value("Boxes and registration"))
                .andExpect(jsonPath("$.items[0].status").value("ARCHIVED"))
                .andExpect(jsonPath("$.items[0].area").value("WORK"))
                .andExpect(jsonPath("$.items[0].createdDate").isNotEmpty())
                .andExpect(jsonPath("$.totalCount").value(2));
    }

    @Test
    void thatListingProjectsByStatusAndAreaShouldResultIntoTheMatchingProjectsOnly() throws Exception {
        // given
        save("Move to Cologne", ProjectStatus.ACTIVE, LifeArea.PERSONAL);
        save("Tax return", ProjectStatus.PROPOSED, LifeArea.PERSONAL);
        save("Quarter planning", ProjectStatus.PROPOSED, LifeArea.WORK);
        var matching = save("Team event", ProjectStatus.PROPOSED, LifeArea.WORK);
        save("Old event", ProjectStatus.REJECTED, LifeArea.WORK);

        // when / then
        mockMvc.perform(get("/projects").param("status", "PROPOSED").param("area", "WORK").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(2));
        mockMvc.perform(get("/projects").param("status", "PROPOSED").param("area", "PERSONAL", "WORK").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(3));
        assertThat(matching.status()).isEqualTo(ProjectStatus.PROPOSED);
    }

    @Test
    void thatListingProjectsWithAnUnknownStatusOrAreaShouldResultIntoABadRequest() throws Exception {
        // when / then
        mockMvc.perform(get("/projects").param("status", "UNKNOWN").with(jwt())).andExpect(status().isBadRequest());
        mockMvc.perform(get("/projects").param("area", "UNKNOWN").with(jwt())).andExpect(status().isBadRequest());
    }

    @Test
    void thatListingProjectsWithoutTokenShouldResultIntoUnauthorized() throws Exception {
        // when / then
        mockMvc.perform(get("/projects")).andExpect(status().isUnauthorized());
    }

    @Test
    void thatGettingAProjectShouldResultIntoItsDataAndAudit() throws Exception {
        // given
        var project = save("Move to Cologne", ProjectStatus.ACTIVE, LifeArea.PERSONAL);

        // when / then
        mockMvc.perform(get("/projects/{id}", project.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Move to Cologne"))
                .andExpect(jsonPath("$.data.description").value("Boxes and registration"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.area").value("PERSONAL"))
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(jsonPath("$.audit.version").value(0));
    }

    @Test
    void thatGettingAnUnknownProjectShouldResultIntoNotFound() throws Exception {
        // when / then
        mockMvc.perform(get("/projects/{id}", UUID.randomUUID()).with(jwt())).andExpect(status().isNotFound());
    }

    @Test
    void thatCreatingAProjectShouldResultIntoAnActiveProjectWithTrimmedNameAndNoBlankDescription() throws Exception {
        // when
        var result = mockMvc.perform(post("/projects").with(jwt()).contentType(MediaType.APPLICATION_JSON).content("""
                {"name": "  Move to Cologne ", "description": "   ", "area": "PERSONAL"}
                """));

        // then
        result.andExpect(status().isCreated()).andExpect(jsonPath("$.id").isNotEmpty());
        var created = projectRepository.findAll().iterator().next();
        assertThat(created.name()).isEqualTo("Move to Cologne");
        assertThat(created.nameKey()).isEqualTo("move to cologne");
        assertThat(created.description()).isNull();
        assertThat(created.status()).isEqualTo(ProjectStatus.ACTIVE);
        assertThat(created.area()).isEqualTo(LifeArea.PERSONAL);
    }

    @Test
    void thatCreatingAProjectWithTheNameOfAnotherProjectOfTheAreaShouldResultIntoAConflict() throws Exception {
        // given
        save("Move to Cologne", ProjectStatus.ARCHIVED, LifeArea.PERSONAL);

        // when / then
        mockMvc.perform(post("/projects").with(jwt()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"name": "MOVE TO COLOGNE", "area": "PERSONAL"}
                        """))
                .andExpect(status().isConflict());
        assertThat(projectRepository.count()).isEqualTo(1);
    }

    @Test
    void thatCreatingAProjectWithTheNameOfAProjectOfAnotherAreaOrARejectedProjectShouldResultIntoACreatedProject()
            throws Exception {
        // given
        save("Move to Cologne", ProjectStatus.ACTIVE, LifeArea.WORK);
        save("Tax return", ProjectStatus.REJECTED, LifeArea.PERSONAL);

        // when / then
        mockMvc.perform(post("/projects").with(jwt()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"name": "Move to Cologne", "area": "PERSONAL"}
                        """))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/projects").with(jwt()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"name": "Tax return", "area": "PERSONAL"}
                        """))
                .andExpect(status().isCreated());
    }

    @Test
    void thatCreatingAProjectWithoutNameOrAreaShouldResultIntoABadRequest() throws Exception {
        // when / then
        mockMvc.perform(post("/projects").with(jwt()).contentType(MediaType.APPLICATION_JSON).content("""
                {"name": "  ", "area": "PERSONAL"}
                """)).andExpect(status().isBadRequest());
        mockMvc.perform(post("/projects").with(jwt()).contentType(MediaType.APPLICATION_JSON).content("""
                {"name": "Move to Cologne"}
                """)).andExpect(status().isBadRequest());
        assertThat(projectRepository.count()).isZero();
    }

    @Test
    void thatUpdatingAProjectShouldResultIntoTheNewNameAndDescription() throws Exception {
        // given
        var project = save("Move to Cologne", ProjectStatus.PROPOSED, LifeArea.PERSONAL);

        // when / then
        mockMvc.perform(put("/projects/{id}", project.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"name": "Move to Bonn", "version": 0}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Move to Bonn"))
                .andExpect(jsonPath("$.data.description").doesNotExist())
                .andExpect(jsonPath("$.data.status").value("PROPOSED"))
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(jsonPath("$.audit.version").value(1));
    }

    @Test
    void thatUpdatingAProjectWithItsOwnNameAgainShouldResultIntoAnUpdatedProject() throws Exception {
        // given
        var project = save("Move to Cologne", ProjectStatus.ACTIVE, LifeArea.PERSONAL);

        // when / then
        mockMvc.perform(put("/projects/{id}", project.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"name": "move to cologne", "description": "New", "version": 0}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.description").value("New"));
    }

    @Test
    void thatUpdatingAProjectToTheNameOfAnotherProjectShouldResultIntoAConflict() throws Exception {
        // given
        save("Tax return", ProjectStatus.ACTIVE, LifeArea.PERSONAL);
        var project = save("Move to Cologne", ProjectStatus.ACTIVE, LifeArea.PERSONAL);

        // when / then
        mockMvc.perform(put("/projects/{id}", project.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"name": "Tax Return", "version": 0}
                        """))
                .andExpect(status().isConflict());
    }

    @Test
    void thatUpdatingAProjectInAnOutdatedVersionShouldResultIntoAConflict() throws Exception {
        // given
        var project = save("Move to Cologne", ProjectStatus.ACTIVE, LifeArea.PERSONAL);

        // when / then
        mockMvc.perform(put("/projects/{id}", project.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"name": "Move to Bonn", "version": 3}
                        """))
                .andExpect(status().isConflict());
    }

    @Test
    void thatUpdatingAnArchivedOrRejectedProjectShouldResultIntoAConflict() throws Exception {
        // given
        var archived = save("Move to Cologne", ProjectStatus.ARCHIVED, LifeArea.PERSONAL);
        var rejected = save("Tax return", ProjectStatus.REJECTED, LifeArea.PERSONAL);

        // when / then
        for (var project : new Project[] {archived, rejected}) {
            mockMvc.perform(put("/projects/{id}", project.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"name": "Renamed", "version": 0}
                                    """))
                    .andExpect(status().isConflict());
        }
    }

    @Test
    void thatUpdatingAProjectWithoutNameShouldResultIntoABadRequest() throws Exception {
        // given
        var project = save("Move to Cologne", ProjectStatus.ACTIVE, LifeArea.PERSONAL);

        // when / then
        mockMvc.perform(put("/projects/{id}", project.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON).content("""
                {"name": " ", "version": 0}
                """)).andExpect(status().isBadRequest());
    }

    @Test
    void thatUpdatingAnUnknownProjectShouldResultIntoNotFound() throws Exception {
        // when / then
        mockMvc.perform(put("/projects/{id}", UUID.randomUUID()).with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Renamed", "version": 0}
                                """))
                .andExpect(status().isNotFound());
    }

    @Test
    void thatArchivingAnActiveProjectShouldResultIntoAnArchivedProject() throws Exception {
        // given
        var project = save("Move to Cologne", ProjectStatus.ACTIVE, LifeArea.PERSONAL);

        // when / then
        mockMvc.perform(post("/projects/{id}/archive", project.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ARCHIVED"))
                .andExpect(jsonPath("$.audit.version").value(1));
    }

    @Test
    void thatArchivingAnArchivedProjectShouldResultIntoAnUnchangedProject() throws Exception {
        // given
        var project = save("Move to Cologne", ProjectStatus.ARCHIVED, LifeArea.PERSONAL);

        // when / then
        mockMvc.perform(post("/projects/{id}/archive", project.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.audit.version").value(0));
    }

    @Test
    void thatArchivingAProposedProjectShouldResultIntoAConflict() throws Exception {
        // given
        var project = save("Move to Cologne", ProjectStatus.PROPOSED, LifeArea.PERSONAL);

        // when / then
        mockMvc.perform(post("/projects/{id}/archive", project.id()).with(jwt())).andExpect(status().isConflict());
    }

    @Test
    void thatReactivatingAnArchivedProjectShouldResultIntoAnActiveProject() throws Exception {
        // given
        var project = save("Move to Cologne", ProjectStatus.ARCHIVED, LifeArea.PERSONAL);

        // when / then
        mockMvc.perform(post("/projects/{id}/reactivate", project.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));
    }

    @Test
    void thatConfirmingAProposedProjectShouldResultIntoAnActiveProject() throws Exception {
        // given
        var project = save("Move to Cologne", ProjectStatus.PROPOSED, LifeArea.PERSONAL);

        // when / then
        mockMvc.perform(post("/projects/{id}/confirm", project.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));
    }

    @Test
    void thatRejectingAProposedProjectShouldResultIntoARejectedProject() throws Exception {
        // given
        var project = save("Move to Cologne", ProjectStatus.PROPOSED, LifeArea.PERSONAL);

        // when / then
        mockMvc.perform(post("/projects/{id}/reject", project.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REJECTED"));
    }

    @Test
    void thatRejectingAnActiveProjectShouldResultIntoAConflict() throws Exception {
        // given
        var project = save("Move to Cologne", ProjectStatus.ACTIVE, LifeArea.PERSONAL);

        // when / then
        mockMvc.perform(post("/projects/{id}/reject", project.id()).with(jwt())).andExpect(status().isConflict());
    }

    @Test
    void thatChangingTheStatusOfAnUnknownProjectShouldResultIntoNotFound() throws Exception {
        // when / then
        mockMvc.perform(post("/projects/{id}/confirm", UUID.randomUUID()).with(jwt())).andExpect(status().isNotFound());
    }

    @Test
    void thatARequestForwardedByTraefikFromTheOwnHttpsOriginShouldResultIntoNoCorsRejection() throws Exception {
        // given
        // Behind Traefik the service is called via http, while the browser sends its https origin.
        var request = post("/projects/{id}/archive", UUID.randomUUID())
                .with(jwt())
                .header(HttpHeaders.ORIGIN, "https://andy.internal")
                .header("X-Forwarded-Proto", "https")
                .header("X-Forwarded-Host", "andy.internal");

        // when
        var result = mockMvc.perform(request);

        // then
        result.andExpect(status().isNotFound());
    }

    private Project save(String name, ProjectStatus status, LifeArea area) {
        return projectRepository.save(Project.builder()
                .name(name)
                .nameKey(name.toLowerCase())
                .description("Boxes and registration")
                .status(status)
                .area(area)
                .build());
    }
}
