package de.kirchrath.andy.contract.inbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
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

import de.kirchrath.andy.contract.config.TestcontainersConfig;
import de.kirchrath.andy.contract.data.entity.LifeArea;
import de.kirchrath.andy.contract.data.entity.Contract;
import de.kirchrath.andy.contract.data.entity.OriginSource;
import de.kirchrath.andy.contract.data.repository.ProjectProjectionRepository;
import de.kirchrath.andy.contract.data.entity.ProjectStatus;
import de.kirchrath.andy.contract.data.entity.ProjectProjection;
import de.kirchrath.andy.contract.data.entity.ContractSource;
import de.kirchrath.andy.contract.data.entity.ContractStatus;
import de.kirchrath.andy.contract.data.entity.ContractTag;
import de.kirchrath.andy.contract.data.repository.CoreContractProjectionRepository;
import de.kirchrath.andy.contract.data.repository.ContractRepository;
import de.kirchrath.andy.contract.data.repository.ContractTagRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class ContractControllerTest {

    private static final OffsetDateTime DUE_DATE = OffsetDateTime.parse("2026-11-30T12:00:00+01:00");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ContractRepository contractRepository;

    @Autowired
    private ContractTagRepository contractTagRepository;

    @Autowired
    private JdbcAggregateTemplate aggregateTemplate;

    @Autowired
    private CoreContractProjectionRepository projectionRepository;

    @Autowired
    private ProjectProjectionRepository projectProjectionRepository;

    @BeforeEach
    void setUp() {
        projectProjectionRepository.deleteAll();
        contractTagRepository.deleteAll();
        contractRepository.deleteAll();
        projectionRepository.deleteAll();
    }

    @Test
    void thatListingContractsShouldResultIntoDueContractsFirstAndContractsWithoutCancellationDeadlineLast() throws Exception {
        // given
        var withoutCancellationDeadline = save("Without due date", null, ContractStatus.ACTIVE);
        var later = save("Later", DUE_DATE.plusDays(1), ContractStatus.ENDED);
        var sooner = save("Sooner", DUE_DATE, ContractStatus.ACTIVE);

        // when / then
        mockMvc.perform(get("/contracts").param("page", "0").param("size", "10").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(
                        sooner.id().toString(), later.id().toString(), withoutCancellationDeadline.id().toString())))
                .andExpect(jsonPath("$.items[0].counterparty").value("Sooner"))
                .andExpect(jsonPath("$.items[0].area").value("PERSONAL"))
                .andExpect(jsonPath("$.items[0].status").value("ACTIVE"))
                .andExpect(jsonPath("$.items[0].edited").value(false))
                .andExpect(jsonPath("$.items[2].cancellationDeadline").doesNotExist())
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.totalCount").value(3));
    }

    @Test
    void thatListingTheSecondPageShouldResultIntoTheRemainingContracts() throws Exception {
        // given
        var first = save("First", DUE_DATE, ContractStatus.ACTIVE);
        var second = save("Second", DUE_DATE.plusDays(1), ContractStatus.ACTIVE);
        var third = save("Third", null, ContractStatus.ACTIVE);

        // when / then
        mockMvc.perform(get("/contracts").param("page", "1").param("size", "2").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(third.id().toString())))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.totalCount").value(3));
        mockMvc.perform(get("/contracts").param("page", "0").param("size", "2").with(jwt()))
                .andExpect(jsonPath("$.items[*].id").value(contains(first.id().toString(), second.id().toString())));
    }

    @Test
    void thatListingContractsByStatusShouldResultIntoTheMatchingContractsOnly() throws Exception {
        // given
        save("Open", DUE_DATE, ContractStatus.ACTIVE);
        var done = save("Done", DUE_DATE, ContractStatus.ENDED);

        // when / then
        mockMvc.perform(get("/contracts").param("status", "ENDED").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(done.id().toString())))
                .andExpect(jsonPath("$.totalCount").value(1));
    }

    @Test
    void thatListingContractsByAreaShouldResultIntoTheContractsOfThisAreaOnly() throws Exception {
        // given
        save("Buy flowers", DUE_DATE, ContractStatus.ACTIVE, LifeArea.PERSONAL);
        var work = save("Prepare the review", DUE_DATE, ContractStatus.ACTIVE, LifeArea.WORK);

        // when / then
        mockMvc.perform(get("/contracts").param("area", "WORK").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(work.id().toString())))
                .andExpect(jsonPath("$.items[0].area").value("WORK"))
                .andExpect(jsonPath("$.totalCount").value(1));
    }

    @Test
    void thatListingContractsByStatusAndAreaShouldResultIntoTheContractsMatchingBoth() throws Exception {
        // given
        save("Buy flowers", DUE_DATE, ContractStatus.ENDED, LifeArea.PERSONAL);
        save("Prepare the review", DUE_DATE, ContractStatus.ACTIVE, LifeArea.WORK);
        var doneWork = save("Book the room", DUE_DATE, ContractStatus.ENDED, LifeArea.WORK);

        // when / then
        mockMvc.perform(get("/contracts").param("status", "ENDED").param("area", "WORK").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(doneWork.id().toString())))
                .andExpect(jsonPath("$.totalCount").value(1));
    }

    @Test
    void thatListingContractsOfSeveralAreasShouldResultIntoTheContractsOfTheseAreas() throws Exception {
        // given
        save("Buy flowers", DUE_DATE, ContractStatus.ACTIVE, LifeArea.PERSONAL);
        save("Prepare the review", DUE_DATE, ContractStatus.ACTIVE, LifeArea.WORK);

        // when / then
        mockMvc.perform(get("/contracts").param("area", "PERSONAL", "WORK").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(2));
    }

    @Test
    void thatListingContractsDueInARangeShouldResultIntoTheOpenAndDoneContractsDueInIt() throws Exception {
        // given
        var late = save("Late", DUE_DATE.plusHours(1), ContractStatus.ENDED);
        var early = save("Early", DUE_DATE, ContractStatus.ACTIVE);
        save("Before", DUE_DATE.minusDays(1), ContractStatus.ACTIVE);
        save("After", DUE_DATE.plusDays(1), ContractStatus.ACTIVE);
        save("Without due date", null, ContractStatus.ACTIVE);

        // when / then
        mockMvc.perform(get("/contracts/deadlines")
                        .param("from", "2026-11-30T00:00:00+01:00")
                        .param("to", "2026-12-01T12:00:00+01:00")
                        .with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(early.id().toString(), late.id().toString())))
                .andExpect(jsonPath("$.items[1].status").value("ENDED"))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.totalCount").value(2));
    }

    @Test
    void thatListingContractsDueInARangeByAreaAndProjectShouldResultIntoTheMatchingContractsOnly() throws Exception {
        // given
        var projectId = project(LifeArea.WORK, ProjectStatus.ACTIVE);
        var inProject = saveInProject(LifeArea.WORK, projectId, ContractStatus.ACTIVE);
        contractRepository.save(inProject.toBuilder().cancellationDeadline(DUE_DATE).build());
        save("Other work", DUE_DATE, ContractStatus.ACTIVE, LifeArea.WORK);
        save("Personal", DUE_DATE, ContractStatus.ACTIVE, LifeArea.PERSONAL);

        // when / then
        mockMvc.perform(get("/contracts/deadlines")
                        .param("from", "2026-11-30T00:00:00+01:00")
                        .param("to", "2026-12-01T00:00:00+01:00")
                        .param("area", "WORK")
                        .with(jwt()))
                .andExpect(jsonPath("$.totalCount").value(2));
        mockMvc.perform(get("/contracts/deadlines")
                        .param("from", "2026-11-30T00:00:00+01:00")
                        .param("to", "2026-12-01T00:00:00+01:00")
                        .param("area", "WORK")
                        .param("project", projectId.toString())
                        .with(jwt()))
                .andExpect(jsonPath("$.items[*].id").value(contains(inProject.id().toString())))
                .andExpect(jsonPath("$.totalCount").value(1));
    }

    @Test
    void thatListingContractsDueInARangeWithoutARangeShouldResultIntoABadRequest() throws Exception {
        // when / then
        mockMvc.perform(get("/contracts/deadlines").with(jwt())).andExpect(status().isBadRequest());
    }

    @Test
    void thatListingContractsDueInARangeWithoutTokenShouldResultIntoUnauthorized() throws Exception {
        // when / then
        mockMvc.perform(get("/contracts/deadlines")).andExpect(status().isUnauthorized());
    }

    @Test
    void thatListingContractsByTagShouldResultIntoTheContractsWithThisTagOnly() throws Exception {
        // given
        var tagged = save("Tagged", DUE_DATE, ContractStatus.ACTIVE);
        tag(tagged, "tax", "home");
        var other = save("Other", DUE_DATE, ContractStatus.ACTIVE);
        tag(other, "home");
        save("Untagged", DUE_DATE, ContractStatus.ACTIVE);

        // when / then
        mockMvc.perform(get("/contracts").param("tag", " #Tax ").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(tagged.id().toString())))
                .andExpect(jsonPath("$.items[0].tags").value(contains("home", "tax")))
                .andExpect(jsonPath("$.totalCount").value(1));
        mockMvc.perform(get("/contracts").param("tag", "home").with(jwt()))
                .andExpect(jsonPath("$.totalCount").value(2));
    }

    @Test
    void thatListingContractsByAnUnknownTagShouldResultIntoAnEmptyList() throws Exception {
        // given
        tag(save("Tagged", DUE_DATE, ContractStatus.ACTIVE), "tax");

        // when / then
        mockMvc.perform(get("/contracts").param("tag", "unknown").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.totalPages").value(0))
                .andExpect(jsonPath("$.totalCount").value(0));
        mockMvc.perform(get("/contracts").param("tag", "###").with(jwt()))
                .andExpect(jsonPath("$.totalCount").value(0));
    }

    @Test
    void thatListingContractsWithoutTagsShouldResultIntoEmptyTagLists() throws Exception {
        // given
        save("Untagged", DUE_DATE, ContractStatus.ACTIVE);

        // when / then
        mockMvc.perform(get("/contracts").with(jwt()))
                .andExpect(jsonPath("$.items[0].tags").isEmpty())
                .andExpect(content().string(not(containsString(":null"))));
    }

    @Test
    void thatListingTheTagsShouldResultIntoTheSortedTagsOfTheShownAreas() throws Exception {
        // given
        tag(save("Personal", DUE_DATE, ContractStatus.ACTIVE, LifeArea.PERSONAL), "home", "garden");
        tag(save("Work", DUE_DATE, ContractStatus.ACTIVE, LifeArea.WORK), "tax", "home");

        // when / then
        mockMvc.perform(get("/contracts/tags").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(contains("garden", "home", "tax")));
        mockMvc.perform(get("/contracts/tags").param("area", "WORK").with(jwt()))
                .andExpect(jsonPath("$").value(contains("home", "tax")));
    }

    @Test
    void thatUpdatingTheTagsOfAContractShouldResultIntoTheNormalizedTags() throws Exception {
        // given
        var contract = save("Pay the electricity bill", DUE_DATE, ContractStatus.ACTIVE);
        tag(contract, "old");

        // when / then
        mockMvc.perform(put("/contracts/{id}", contract.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"counterparty": "Pay the gas bill", "title": "Contract", "version": 0,
                         "tags": [" #Tax ", "TAX", "Home Office", ""]}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tags").value(contains("home office", "tax")))
                .andExpect(jsonPath("$.data.edited").value(true));
        assertThat(contractTagRepository.findByContractId(contract.id())).extracting(tag -> tag.tag())
                .containsExactlyInAnyOrder("tax", "home office");
    }

    @Test
    void thatUpdatingAContractWithoutTagsShouldResultIntoNoTags() throws Exception {
        // given
        var contract = save("Pay the electricity bill", DUE_DATE, ContractStatus.ACTIVE);
        tag(contract, "old");

        // when / then
        mockMvc.perform(put("/contracts/{id}", contract.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"counterparty": "Pay the gas bill", "title": "Contract", "version": 0}
                        """))
                .andExpect(jsonPath("$.data.tags").isEmpty());
        assertThat(contractTagRepository.findByContractId(contract.id())).isEmpty();
    }

    @Test
    void thatCompletingAContractShouldKeepItsTags() throws Exception {
        // given
        var contract = save("Pay the electricity bill", DUE_DATE, ContractStatus.ACTIVE);
        tag(contract, "tax");

        // when / then
        mockMvc.perform(post("/contracts/{id}/end", contract.id()).with(jwt()))
                .andExpect(jsonPath("$.data.tags").value(contains("tax")));
        mockMvc.perform(get("/contracts/{id}", contract.id()).with(jwt()))
                .andExpect(jsonPath("$.data.tags").value(contains("tax")));
    }

    @Test
    void thatListingContractsWithAnUnknownAreaShouldResultIntoABadRequest() throws Exception {
        // when / then
        mockMvc.perform(get("/contracts").param("area", "UNKNOWN").with(jwt())).andExpect(status().isBadRequest());
    }

    @Test
    void thatListingContractsWithAnUnknownStatusShouldResultIntoABadRequest() throws Exception {
        // when / then
        mockMvc.perform(get("/contracts").param("status", "UNKNOWN").with(jwt())).andExpect(status().isBadRequest());
    }

    @Test
    void thatListingContractsWithoutTokenShouldResultIntoUnauthorized() throws Exception {
        // when / then
        mockMvc.perform(get("/contracts")).andExpect(status().isUnauthorized());
    }

    @Test
    void thatGettingAContractShouldResultIntoItsDataAndAudit() throws Exception {
        // given
        var contract = save("Pay the electricity bill", DUE_DATE, ContractStatus.ACTIVE);

        // when / then
        mockMvc.perform(get("/contracts/{id}", contract.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").doesNotExist())
                .andExpect(jsonPath("$.data.counterparty").value("Pay the electricity bill"))
                .andExpect(jsonPath("$.data.description").value("Before the end of the month"))
                // Dates are returned in the time zone of the server, so the expected text depends on where the test runs.
                .andExpect(jsonPath("$.data.cancellationDeadline").value(DUE_DATE.atZoneSameInstant(ZoneId.systemDefault())
                        .toOffsetDateTime()
                        .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.source").value("CORE"))
                .andExpect(jsonPath("$.data.sourceId").value(contract.sourceId().toString()))
                .andExpect(jsonPath("$.data.area").value("PERSONAL"))
                .andExpect(jsonPath("$.data.edited").value(false))
                .andExpect(jsonPath("$.audit.version").value(0));
    }

    @Test
    void thatGettingAnUnknownContractShouldResultIntoNotFound() throws Exception {
        // when / then
        mockMvc.perform(get("/contracts/{id}", UUID.randomUUID()).with(jwt())).andExpect(status().isNotFound());
    }

    @Test
    void thatUpdatingAContractShouldResultIntoAnEditedContract() throws Exception {
        // given
        var contract = save("Pay the electricity bill", DUE_DATE, ContractStatus.ACTIVE);

        // when / then
        mockMvc.perform(put("/contracts/{id}", contract.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"counterparty": "Pay the gas bill", "title": "Contract", "version": 0}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.counterparty").value("Pay the gas bill"))
                .andExpect(jsonPath("$.data.description").doesNotExist())
                .andExpect(jsonPath("$.data.cancellationDeadline").doesNotExist())
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(jsonPath("$.data.edited").value(true))
                .andExpect(jsonPath("$.audit.version").value(1));
        assertThat(contractRepository.findById(contract.id())).get().extracting(Contract::counterparty).isEqualTo("Pay the gas bill");
    }

    @Test
    void thatUpdatingAContractWithAnotherAreaShouldResultIntoTheUnchangedArea() throws Exception {
        // given
        var contract = save("Pay the electricity bill", DUE_DATE, ContractStatus.ACTIVE);

        // when / then
        mockMvc.perform(put("/contracts/{id}", contract.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"counterparty": "Pay the gas bill", "title": "Contract", "area": "WORK", "version": 0}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.area").value("PERSONAL"));
        assertThat(contractRepository.findById(contract.id())).get().extracting(Contract::area).isEqualTo(LifeArea.PERSONAL);
    }

    @Test
    void thatUpdatingAContractInAnOutdatedVersionShouldResultIntoAConflict() throws Exception {
        // given
        var contract = save("Pay the electricity bill", DUE_DATE, ContractStatus.ACTIVE);

        // when / then
        mockMvc.perform(put("/contracts/{id}", contract.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"counterparty": "Pay the gas bill", "title": "Contract", "version": 3}
                        """))
                .andExpect(status().isConflict());
        assertThat(contractRepository.findById(contract.id())).get().extracting(Contract::edited).isEqualTo(false);
    }

    @Test
    void thatUpdatingAContractWithoutTitleShouldResultIntoABadRequest() throws Exception {
        // given
        var contract = save("Pay the electricity bill", DUE_DATE, ContractStatus.ACTIVE);

        // when / then
        mockMvc.perform(put("/contracts/{id}", contract.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"counterparty": " ", "title": "Contract", "version": 0}
                        """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void thatEndingAnActiveContractShouldResultIntoAnEndedContract() throws Exception {
        // given
        var contract = save("Pay the electricity bill", DUE_DATE, ContractStatus.ACTIVE);

        // when / then
        mockMvc.perform(post("/contracts/{id}/end", contract.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ENDED"))
                .andExpect(jsonPath("$.data.cancelledDate").doesNotExist())
                .andExpect(jsonPath("$.data.edited").value(true))
                .andExpect(jsonPath("$.audit.version").value(1));
    }

    @Test
    void thatEndingAnEndedContractShouldResultIntoAnUnchangedContract() throws Exception {
        // given
        var contract = save("Pay the electricity bill", DUE_DATE, ContractStatus.ENDED);

        // when / then
        mockMvc.perform(post("/contracts/{id}/end", contract.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ENDED"))
                .andExpect(jsonPath("$.audit.version").value(0));
    }

    @Test
    void thatCancellingAnEndedContractShouldResultIntoACancelledContractWithCancellationDate() throws Exception {
        // given
        var contract = save("Pay the electricity bill", DUE_DATE, ContractStatus.ENDED);

        // when / then
        mockMvc.perform(post("/contracts/{id}/cancel", contract.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.cancelledDate").isNotEmpty())
                .andExpect(jsonPath("$.data.edited").value(true))
                .andExpect(jsonPath("$.audit.version").value(1));
    }

    @Test
    void thatCancellingACancelledContractShouldResultIntoAnUnchangedContract() throws Exception {
        // given
        var contract = save("Pay the electricity bill", DUE_DATE, ContractStatus.CANCELLED);

        // when / then
        mockMvc.perform(post("/contracts/{id}/cancel", contract.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.audit.version").value(0));
    }

    @Test
    void thatReactivatingAnEndedContractShouldResultIntoAnActiveContract() throws Exception {
        // given
        var contract = save("Pay the electricity bill", DUE_DATE, ContractStatus.ENDED);

        // when / then
        mockMvc.perform(post("/contracts/{id}/reactivate", contract.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.cancelledDate").doesNotExist())
                .andExpect(jsonPath("$.data.edited").value(true))
                .andExpect(jsonPath("$.audit.version").value(1));
    }

    @Test
    void thatReactivatingAnActiveContractShouldResultIntoAnUnchangedContract() throws Exception {
        // given
        var contract = save("Pay the electricity bill", DUE_DATE, ContractStatus.ACTIVE);

        // when / then
        mockMvc.perform(post("/contracts/{id}/reactivate", contract.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.audit.version").value(0));
    }

    private void tag(Contract contract, String... tags) {
        for (var tag : tags) {
            aggregateTemplate.insert(new ContractTag(null, contract.id(), tag));
        }
    }

    private Contract save(String title, OffsetDateTime cancellationDeadline, ContractStatus status) {
        return save(title, cancellationDeadline, status, LifeArea.PERSONAL);
    }

    private Contract save(String title, OffsetDateTime cancellationDeadline, ContractStatus status, LifeArea area) {
        return contractRepository.save(Contract.builder()
                .source(ContractSource.CORE)
                .sourceId(UUID.randomUUID())
                .area(area)
                .counterparty(title)
                .title("Contract")
                .description("Before the end of the month")
                .cancellationDeadline(cancellationDeadline)
                .status(status)
                .cancelledDate(status == ContractStatus.ENDED ? DUE_DATE : null)
                .edited(false)
                .build());
    }

    @Test
    void thatListingContractsByProjectShouldResultIntoContractsOfThisProjectOnly() throws Exception {
        // given
        var projectId = UUID.randomUUID();
        var first = saveInProject(LifeArea.PERSONAL, projectId, ContractStatus.ACTIVE);
        var second = saveInProject(LifeArea.PERSONAL, projectId, ContractStatus.ENDED);
        saveInProject(LifeArea.PERSONAL, UUID.randomUUID(), ContractStatus.ACTIVE);
        saveInProject(LifeArea.PERSONAL, null, ContractStatus.ACTIVE);

        // when / then
        mockMvc.perform(get("/contracts").param("project", projectId.toString()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id")
                        .value(containsInAnyOrder(first.id().toString(), second.id().toString())))
                .andExpect(jsonPath("$.items[0].projectId").value(projectId.toString()))
                .andExpect(jsonPath("$.totalCount").value(2));
        mockMvc.perform(get("/contracts").param("project", projectId.toString()).param("status", "ACTIVE").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(first.id().toString())));
    }

    @Test
    void thatUpdatingaContractWithAnActiveProjectOfTheAreaShouldResultIntoThatProject() throws Exception {
        // given
        var contract = saveInProject(LifeArea.PERSONAL, null, ContractStatus.ACTIVE);
        var projectId = project(LifeArea.PERSONAL, ProjectStatus.ACTIVE);

        // when / then
        mockMvc.perform(update(contract, projectId, 0))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.projectId").value(projectId.toString()))
                .andExpect(jsonPath("$.data.edited").value(true));
        assertThat(contractRepository.findById(contract.id())).get().extracting(Contract::projectId).isEqualTo(projectId);
    }

    @Test
    void thatUpdatingaContractWithAnUnknownOrForeignOrInactiveProjectShouldResultIntoABadRequest() throws Exception {
        // given
        var contract = saveInProject(LifeArea.PERSONAL, null, ContractStatus.ACTIVE);
        var projects = List.of(
                UUID.randomUUID(),
                project(LifeArea.WORK, ProjectStatus.ACTIVE),
                project(LifeArea.PERSONAL, ProjectStatus.ARCHIVED),
                project(LifeArea.PERSONAL, ProjectStatus.PROPOSED));

        // when / then
        for (var projectId : projects) {
            mockMvc.perform(update(contract, projectId, 0)).andExpect(status().isBadRequest());
        }
        assertThat(contractRepository.findById(contract.id())).get().extracting(Contract::projectId).isNull();
    }

    @Test
    void thatUpdatingaContractKeepsItsProjectEvenIfArchivedAndWithoutProjectIdRemovesIt() throws Exception {
        // given
        var projectId = project(LifeArea.PERSONAL, ProjectStatus.ARCHIVED);
        var contract = saveInProject(LifeArea.PERSONAL, projectId, ContractStatus.ACTIVE);

        // when / then
        mockMvc.perform(update(contract, projectId, 0))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.projectId").value(projectId.toString()));
        mockMvc.perform(update(contract, null, 1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.projectId").doesNotExist());
    }

    private MockHttpServletRequestBuilder update(Contract contract, UUID projectId, long version) {
        var project = projectId == null ? "" : ", \"projectId\": \"" + projectId + "\"";
        return put("/contracts/{id}", contract.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"counterparty\": \"Pay the gas bill\", \"title\": \"Contract\", \"version\": " + version + project + "}");
    }

    private UUID project(LifeArea area, ProjectStatus status) {
        var projectId = UUID.randomUUID();
        projectProjectionRepository.save(new ProjectProjection(null, projectId, 0, area, status));
        return projectId;
    }

    private Contract saveInProject(LifeArea area, UUID projectId, ContractStatus status) {
        return contractRepository.save(Contract.builder()
                .source(ContractSource.CORE)
                .sourceId(UUID.randomUUID())
                .area(area)
                .projectId(projectId)
                .status(status)
                .counterparty("Pay the gas bill")
                .title("Contract")
                .description("Before the end of the month")
                .cancelledDate(null)
                .edited(false)
                .build());
    }

    @Test
    void thatGettingContractWithOriginShouldResultIntoItsOrigin() throws Exception {
        // given
        var saved = saveInProject(LifeArea.PERSONAL, null, ContractStatus.ACTIVE);
        var withOrigin = contractRepository.save(saved.toBuilder()
                .originSource(OriginSource.MAIL)
                .originFrom("Power company <billing@power.test>")
                .originSubject("Contract 4711")
                .build());
        var withoutOrigin = saveInProject(LifeArea.PERSONAL, null, ContractStatus.ACTIVE);

        // when / then
        mockMvc.perform(get("/contracts/{id}", withOrigin.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.origin.source").value("MAIL"))
                .andExpect(jsonPath("$.data.origin.from").value("Power company <billing@power.test>"))
                .andExpect(jsonPath("$.data.origin.subject").value("Contract 4711"));
        mockMvc.perform(get("/contracts/{id}", withoutOrigin.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.origin").doesNotExist());
    }

    @Test
    void thatARequestForwardedByTraefikFromTheOwnHttpsOriginShouldResultIntoNoCorsRejection() throws Exception {
        // given
        // Behind Traefik the service is called via http, while the browser sends its https origin.
        var request = post("/contracts/{id}/end", UUID.randomUUID())
                .with(jwt())
                .header(HttpHeaders.ORIGIN, "https://andy.internal")
                .header("X-Forwarded-Proto", "https")
                .header("X-Forwarded-Host", "andy.internal");

        // when
        var result = mockMvc.perform(request);

        // then
        result.andExpect(status().isNotFound());
    }
}
