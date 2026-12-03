package de.kirchrath.andy.invoice.inbound;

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

import de.kirchrath.andy.invoice.config.TestcontainersConfig;
import de.kirchrath.andy.invoice.data.entity.LifeArea;
import de.kirchrath.andy.invoice.data.entity.Invoice;
import de.kirchrath.andy.invoice.data.entity.OriginSource;
import de.kirchrath.andy.invoice.data.repository.ProjectProjectionRepository;
import de.kirchrath.andy.invoice.data.entity.ProjectStatus;
import de.kirchrath.andy.invoice.data.entity.ProjectProjection;
import de.kirchrath.andy.invoice.data.entity.InvoiceSource;
import de.kirchrath.andy.invoice.data.entity.InvoiceStatus;
import de.kirchrath.andy.invoice.data.entity.InvoiceTag;
import de.kirchrath.andy.invoice.data.repository.CoreInvoiceProjectionRepository;
import de.kirchrath.andy.invoice.data.repository.InvoiceRepository;
import de.kirchrath.andy.invoice.data.repository.InvoiceTagRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class InvoiceControllerTest {

    private static final OffsetDateTime DUE_DATE = OffsetDateTime.parse("2026-11-30T12:00:00+01:00");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private InvoiceRepository invoiceRepository;

    @Autowired
    private InvoiceTagRepository invoiceTagRepository;

    @Autowired
    private JdbcAggregateTemplate aggregateTemplate;

    @Autowired
    private CoreInvoiceProjectionRepository projectionRepository;

    @Autowired
    private ProjectProjectionRepository projectProjectionRepository;

    @BeforeEach
    void setUp() {
        projectProjectionRepository.deleteAll();
        invoiceTagRepository.deleteAll();
        invoiceRepository.deleteAll();
        projectionRepository.deleteAll();
    }

    @Test
    void thatListingInvoicesShouldResultIntoDueInvoicesFirstAndInvoicesWithoutDueDateLast() throws Exception {
        // given
        var withoutDueDate = save("Without due date", null, InvoiceStatus.OPEN);
        var later = save("Later", DUE_DATE.plusDays(1), InvoiceStatus.PAID);
        var sooner = save("Sooner", DUE_DATE, InvoiceStatus.OPEN);

        // when / then
        mockMvc.perform(get("/invoices").param("page", "0").param("size", "10").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(
                        sooner.id().toString(), later.id().toString(), withoutDueDate.id().toString())))
                .andExpect(jsonPath("$.items[0].issuer").value("Sooner"))
                .andExpect(jsonPath("$.items[0].area").value("PERSONAL"))
                .andExpect(jsonPath("$.items[0].status").value("OPEN"))
                .andExpect(jsonPath("$.items[0].edited").value(false))
                .andExpect(jsonPath("$.items[2].dueDate").doesNotExist())
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.totalCount").value(3));
    }

    @Test
    void thatListingTheSecondPageShouldResultIntoTheRemainingInvoices() throws Exception {
        // given
        var first = save("First", DUE_DATE, InvoiceStatus.OPEN);
        var second = save("Second", DUE_DATE.plusDays(1), InvoiceStatus.OPEN);
        var third = save("Third", null, InvoiceStatus.OPEN);

        // when / then
        mockMvc.perform(get("/invoices").param("page", "1").param("size", "2").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(third.id().toString())))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.totalCount").value(3));
        mockMvc.perform(get("/invoices").param("page", "0").param("size", "2").with(jwt()))
                .andExpect(jsonPath("$.items[*].id").value(contains(first.id().toString(), second.id().toString())));
    }

    @Test
    void thatListingInvoicesByStatusShouldResultIntoTheMatchingInvoicesOnly() throws Exception {
        // given
        save("Open", DUE_DATE, InvoiceStatus.OPEN);
        var done = save("Done", DUE_DATE, InvoiceStatus.PAID);

        // when / then
        mockMvc.perform(get("/invoices").param("status", "PAID").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(done.id().toString())))
                .andExpect(jsonPath("$.totalCount").value(1));
    }

    @Test
    void thatListingInvoicesByAreaShouldResultIntoTheInvoicesOfThisAreaOnly() throws Exception {
        // given
        save("Buy flowers", DUE_DATE, InvoiceStatus.OPEN, LifeArea.PERSONAL);
        var work = save("Prepare the review", DUE_DATE, InvoiceStatus.OPEN, LifeArea.WORK);

        // when / then
        mockMvc.perform(get("/invoices").param("area", "WORK").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(work.id().toString())))
                .andExpect(jsonPath("$.items[0].area").value("WORK"))
                .andExpect(jsonPath("$.totalCount").value(1));
    }

    @Test
    void thatListingInvoicesByStatusAndAreaShouldResultIntoTheInvoicesMatchingBoth() throws Exception {
        // given
        save("Buy flowers", DUE_DATE, InvoiceStatus.PAID, LifeArea.PERSONAL);
        save("Prepare the review", DUE_DATE, InvoiceStatus.OPEN, LifeArea.WORK);
        var doneWork = save("Book the room", DUE_DATE, InvoiceStatus.PAID, LifeArea.WORK);

        // when / then
        mockMvc.perform(get("/invoices").param("status", "PAID").param("area", "WORK").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(doneWork.id().toString())))
                .andExpect(jsonPath("$.totalCount").value(1));
    }

    @Test
    void thatListingInvoicesOfSeveralAreasShouldResultIntoTheInvoicesOfTheseAreas() throws Exception {
        // given
        save("Buy flowers", DUE_DATE, InvoiceStatus.OPEN, LifeArea.PERSONAL);
        save("Prepare the review", DUE_DATE, InvoiceStatus.OPEN, LifeArea.WORK);

        // when / then
        mockMvc.perform(get("/invoices").param("area", "PERSONAL", "WORK").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(2));
    }

    @Test
    void thatListingInvoicesDueInARangeShouldResultIntoTheOpenAndDoneInvoicesDueInIt() throws Exception {
        // given
        var late = save("Late", DUE_DATE.plusHours(1), InvoiceStatus.PAID);
        var early = save("Early", DUE_DATE, InvoiceStatus.OPEN);
        save("Before", DUE_DATE.minusDays(1), InvoiceStatus.OPEN);
        save("After", DUE_DATE.plusDays(1), InvoiceStatus.OPEN);
        save("Without due date", null, InvoiceStatus.OPEN);

        // when / then
        mockMvc.perform(get("/invoices/due")
                        .param("from", "2026-11-30T00:00:00+01:00")
                        .param("to", "2026-12-01T12:00:00+01:00")
                        .with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(early.id().toString(), late.id().toString())))
                .andExpect(jsonPath("$.items[1].status").value("PAID"))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.totalCount").value(2));
    }

    @Test
    void thatListingInvoicesDueInARangeByAreaAndProjectShouldResultIntoTheMatchingInvoicesOnly() throws Exception {
        // given
        var projectId = project(LifeArea.WORK, ProjectStatus.ACTIVE);
        var inProject = saveInProject(LifeArea.WORK, projectId, InvoiceStatus.OPEN);
        invoiceRepository.save(inProject.toBuilder().dueDate(DUE_DATE).build());
        save("Other work", DUE_DATE, InvoiceStatus.OPEN, LifeArea.WORK);
        save("Personal", DUE_DATE, InvoiceStatus.OPEN, LifeArea.PERSONAL);

        // when / then
        mockMvc.perform(get("/invoices/due")
                        .param("from", "2026-11-30T00:00:00+01:00")
                        .param("to", "2026-12-01T00:00:00+01:00")
                        .param("area", "WORK")
                        .with(jwt()))
                .andExpect(jsonPath("$.totalCount").value(2));
        mockMvc.perform(get("/invoices/due")
                        .param("from", "2026-11-30T00:00:00+01:00")
                        .param("to", "2026-12-01T00:00:00+01:00")
                        .param("area", "WORK")
                        .param("project", projectId.toString())
                        .with(jwt()))
                .andExpect(jsonPath("$.items[*].id").value(contains(inProject.id().toString())))
                .andExpect(jsonPath("$.totalCount").value(1));
    }

    @Test
    void thatListingInvoicesDueInARangeWithoutARangeShouldResultIntoABadRequest() throws Exception {
        // when / then
        mockMvc.perform(get("/invoices/due").with(jwt())).andExpect(status().isBadRequest());
    }

    @Test
    void thatListingInvoicesDueInARangeWithoutTokenShouldResultIntoUnauthorized() throws Exception {
        // when / then
        mockMvc.perform(get("/invoices/due")).andExpect(status().isUnauthorized());
    }

    @Test
    void thatListingInvoicesByTagShouldResultIntoTheInvoicesWithThisTagOnly() throws Exception {
        // given
        var tagged = save("Tagged", DUE_DATE, InvoiceStatus.OPEN);
        tag(tagged, "tax", "home");
        var other = save("Other", DUE_DATE, InvoiceStatus.OPEN);
        tag(other, "home");
        save("Untagged", DUE_DATE, InvoiceStatus.OPEN);

        // when / then
        mockMvc.perform(get("/invoices").param("tag", " #Tax ").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(tagged.id().toString())))
                .andExpect(jsonPath("$.items[0].tags").value(contains("home", "tax")))
                .andExpect(jsonPath("$.totalCount").value(1));
        mockMvc.perform(get("/invoices").param("tag", "home").with(jwt()))
                .andExpect(jsonPath("$.totalCount").value(2));
    }

    @Test
    void thatListingInvoicesByAnUnknownTagShouldResultIntoAnEmptyList() throws Exception {
        // given
        tag(save("Tagged", DUE_DATE, InvoiceStatus.OPEN), "tax");

        // when / then
        mockMvc.perform(get("/invoices").param("tag", "unknown").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.totalPages").value(0))
                .andExpect(jsonPath("$.totalCount").value(0));
        mockMvc.perform(get("/invoices").param("tag", "###").with(jwt()))
                .andExpect(jsonPath("$.totalCount").value(0));
    }

    @Test
    void thatListingInvoicesWithoutTagsShouldResultIntoEmptyTagLists() throws Exception {
        // given
        save("Untagged", DUE_DATE, InvoiceStatus.OPEN);

        // when / then
        mockMvc.perform(get("/invoices").with(jwt()))
                .andExpect(jsonPath("$.items[0].tags").isEmpty())
                .andExpect(content().string(not(containsString(":null"))));
    }

    @Test
    void thatListingTheTagsShouldResultIntoTheSortedTagsOfTheShownAreas() throws Exception {
        // given
        tag(save("Personal", DUE_DATE, InvoiceStatus.OPEN, LifeArea.PERSONAL), "home", "garden");
        tag(save("Work", DUE_DATE, InvoiceStatus.OPEN, LifeArea.WORK), "tax", "home");

        // when / then
        mockMvc.perform(get("/invoices/tags").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(contains("garden", "home", "tax")));
        mockMvc.perform(get("/invoices/tags").param("area", "WORK").with(jwt()))
                .andExpect(jsonPath("$").value(contains("home", "tax")));
    }

    @Test
    void thatUpdatingTheTagsOfAInvoiceShouldResultIntoTheNormalizedTags() throws Exception {
        // given
        var invoice = save("Pay the electricity bill", DUE_DATE, InvoiceStatus.OPEN);
        tag(invoice, "old");

        // when / then
        mockMvc.perform(put("/invoices/{id}", invoice.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"issuer": "Pay the gas bill", "amount": 42.5, "currency": "EUR", "version": 0,
                         "tags": [" #Tax ", "TAX", "Home Office", ""]}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tags").value(contains("home office", "tax")))
                .andExpect(jsonPath("$.data.edited").value(true));
        assertThat(invoiceTagRepository.findByInvoiceId(invoice.id())).extracting(tag -> tag.tag())
                .containsExactlyInAnyOrder("tax", "home office");
    }

    @Test
    void thatUpdatingAInvoiceWithoutTagsShouldResultIntoNoTags() throws Exception {
        // given
        var invoice = save("Pay the electricity bill", DUE_DATE, InvoiceStatus.OPEN);
        tag(invoice, "old");

        // when / then
        mockMvc.perform(put("/invoices/{id}", invoice.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"issuer": "Pay the gas bill", "amount": 42.5, "currency": "EUR", "version": 0}
                        """))
                .andExpect(jsonPath("$.data.tags").isEmpty());
        assertThat(invoiceTagRepository.findByInvoiceId(invoice.id())).isEmpty();
    }

    @Test
    void thatCompletingAInvoiceShouldKeepItsTags() throws Exception {
        // given
        var invoice = save("Pay the electricity bill", DUE_DATE, InvoiceStatus.OPEN);
        tag(invoice, "tax");

        // when / then
        mockMvc.perform(post("/invoices/{id}/pay", invoice.id()).with(jwt()))
                .andExpect(jsonPath("$.data.tags").value(contains("tax")));
        mockMvc.perform(get("/invoices/{id}", invoice.id()).with(jwt()))
                .andExpect(jsonPath("$.data.tags").value(contains("tax")));
    }

    @Test
    void thatListingInvoicesWithAnUnknownAreaShouldResultIntoABadRequest() throws Exception {
        // when / then
        mockMvc.perform(get("/invoices").param("area", "UNKNOWN").with(jwt())).andExpect(status().isBadRequest());
    }

    @Test
    void thatListingInvoicesWithAnUnknownStatusShouldResultIntoABadRequest() throws Exception {
        // when / then
        mockMvc.perform(get("/invoices").param("status", "UNKNOWN").with(jwt())).andExpect(status().isBadRequest());
    }

    @Test
    void thatListingInvoicesWithoutTokenShouldResultIntoUnauthorized() throws Exception {
        // when / then
        mockMvc.perform(get("/invoices")).andExpect(status().isUnauthorized());
    }

    @Test
    void thatGettingAInvoiceShouldResultIntoItsDataAndAudit() throws Exception {
        // given
        var invoice = save("Pay the electricity bill", DUE_DATE, InvoiceStatus.OPEN);

        // when / then
        mockMvc.perform(get("/invoices/{id}", invoice.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").doesNotExist())
                .andExpect(jsonPath("$.data.issuer").value("Pay the electricity bill"))
                .andExpect(jsonPath("$.data.description").value("Before the end of the month"))
                // Dates are returned in the time zone of the server, so the expected text depends on where the test runs.
                .andExpect(jsonPath("$.data.dueDate").value(DUE_DATE.atZoneSameInstant(ZoneId.systemDefault())
                        .toOffsetDateTime()
                        .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)))
                .andExpect(jsonPath("$.data.status").value("OPEN"))
                .andExpect(jsonPath("$.data.source").value("CORE"))
                .andExpect(jsonPath("$.data.sourceId").value(invoice.sourceId().toString()))
                .andExpect(jsonPath("$.data.area").value("PERSONAL"))
                .andExpect(jsonPath("$.data.edited").value(false))
                .andExpect(jsonPath("$.audit.version").value(0));
    }

    @Test
    void thatGettingAnUnknownInvoiceShouldResultIntoNotFound() throws Exception {
        // when / then
        mockMvc.perform(get("/invoices/{id}", UUID.randomUUID()).with(jwt())).andExpect(status().isNotFound());
    }

    @Test
    void thatUpdatingAInvoiceShouldResultIntoAnEditedInvoice() throws Exception {
        // given
        var invoice = save("Pay the electricity bill", DUE_DATE, InvoiceStatus.OPEN);

        // when / then
        mockMvc.perform(put("/invoices/{id}", invoice.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"issuer": "Pay the gas bill", "amount": 42.5, "currency": "EUR", "version": 0}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.issuer").value("Pay the gas bill"))
                .andExpect(jsonPath("$.data.description").doesNotExist())
                .andExpect(jsonPath("$.data.dueDate").doesNotExist())
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(jsonPath("$.data.edited").value(true))
                .andExpect(jsonPath("$.audit.version").value(1));
        assertThat(invoiceRepository.findById(invoice.id())).get().extracting(Invoice::issuer).isEqualTo("Pay the gas bill");
    }

    @Test
    void thatUpdatingAInvoiceWithAnotherAreaShouldResultIntoTheUnchangedArea() throws Exception {
        // given
        var invoice = save("Pay the electricity bill", DUE_DATE, InvoiceStatus.OPEN);

        // when / then
        mockMvc.perform(put("/invoices/{id}", invoice.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"issuer": "Pay the gas bill", "amount": 42.5, "currency": "EUR", "area": "WORK", "version": 0}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.area").value("PERSONAL"));
        assertThat(invoiceRepository.findById(invoice.id())).get().extracting(Invoice::area).isEqualTo(LifeArea.PERSONAL);
    }

    @Test
    void thatUpdatingAInvoiceInAnOutdatedVersionShouldResultIntoAConflict() throws Exception {
        // given
        var invoice = save("Pay the electricity bill", DUE_DATE, InvoiceStatus.OPEN);

        // when / then
        mockMvc.perform(put("/invoices/{id}", invoice.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"issuer": "Pay the gas bill", "amount": 42.5, "currency": "EUR", "version": 3}
                        """))
                .andExpect(status().isConflict());
        assertThat(invoiceRepository.findById(invoice.id())).get().extracting(Invoice::edited).isEqualTo(false);
    }

    @Test
    void thatUpdatingAInvoiceWithoutTitleShouldResultIntoABadRequest() throws Exception {
        // given
        var invoice = save("Pay the electricity bill", DUE_DATE, InvoiceStatus.OPEN);

        // when / then
        mockMvc.perform(put("/invoices/{id}", invoice.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"issuer": " ", "amount": 42.5, "currency": "EUR", "version": 0}
                        """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void thatPayingAnOpenInvoiceShouldResultIntoAPaidInvoiceWithPaymentDate() throws Exception {
        // given
        var invoice = save("Pay the electricity bill", DUE_DATE, InvoiceStatus.OPEN);

        // when / then
        mockMvc.perform(post("/invoices/{id}/pay", invoice.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PAID"))
                .andExpect(jsonPath("$.data.paidDate").isNotEmpty())
                .andExpect(jsonPath("$.data.edited").value(true))
                .andExpect(jsonPath("$.audit.version").value(1));
    }

    @Test
    void thatPayingAPaidInvoiceShouldResultIntoAnUnchangedInvoice() throws Exception {
        // given
        var invoice = save("Pay the electricity bill", DUE_DATE, InvoiceStatus.PAID);

        // when / then
        mockMvc.perform(post("/invoices/{id}/pay", invoice.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PAID"))
                .andExpect(jsonPath("$.audit.version").value(0));
    }

    @Test
    void thatCancellingAPaidInvoiceShouldResultIntoACancelledInvoiceWithoutPaymentDate() throws Exception {
        // given
        var invoice = save("Pay the electricity bill", DUE_DATE, InvoiceStatus.PAID);

        // when / then
        mockMvc.perform(post("/invoices/{id}/cancel", invoice.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.paidDate").doesNotExist())
                .andExpect(jsonPath("$.data.edited").value(true))
                .andExpect(jsonPath("$.audit.version").value(1));
    }

    @Test
    void thatCancellingACancelledInvoiceShouldResultIntoAnUnchangedInvoice() throws Exception {
        // given
        var invoice = save("Pay the electricity bill", DUE_DATE, InvoiceStatus.CANCELLED);

        // when / then
        mockMvc.perform(post("/invoices/{id}/cancel", invoice.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.audit.version").value(0));
    }

    @Test
    void thatReopeningAPaidInvoiceShouldResultIntoAnOpenInvoiceWithoutPaymentDate() throws Exception {
        // given
        var invoice = save("Pay the electricity bill", DUE_DATE, InvoiceStatus.PAID);

        // when / then
        mockMvc.perform(post("/invoices/{id}/reopen", invoice.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("OPEN"))
                .andExpect(jsonPath("$.data.paidDate").doesNotExist())
                .andExpect(jsonPath("$.data.edited").value(true))
                .andExpect(jsonPath("$.audit.version").value(1));
    }

    @Test
    void thatReopeningAnOpenInvoiceShouldResultIntoAnUnchangedInvoice() throws Exception {
        // given
        var invoice = save("Pay the electricity bill", DUE_DATE, InvoiceStatus.OPEN);

        // when / then
        mockMvc.perform(post("/invoices/{id}/reopen", invoice.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("OPEN"))
                .andExpect(jsonPath("$.audit.version").value(0));
    }

    private void tag(Invoice invoice, String... tags) {
        for (var tag : tags) {
            aggregateTemplate.insert(new InvoiceTag(null, invoice.id(), tag));
        }
    }

    private Invoice save(String title, OffsetDateTime dueDate, InvoiceStatus status) {
        return save(title, dueDate, status, LifeArea.PERSONAL);
    }

    private Invoice save(String title, OffsetDateTime dueDate, InvoiceStatus status, LifeArea area) {
        return invoiceRepository.save(Invoice.builder()
                .source(InvoiceSource.CORE)
                .sourceId(UUID.randomUUID())
                .area(area)
                .issuer(title)
                .amount(new java.math.BigDecimal("42.50"))
                .currency("EUR")
                .description("Before the end of the month")
                .dueDate(dueDate)
                .status(status)
                .paidDate(status == InvoiceStatus.PAID ? DUE_DATE : null)
                .edited(false)
                .build());
    }

    @Test
    void thatListingInvoicesByProjectShouldResultIntoInvoicesOfThisProjectOnly() throws Exception {
        // given
        var projectId = UUID.randomUUID();
        var first = saveInProject(LifeArea.PERSONAL, projectId, InvoiceStatus.OPEN);
        var second = saveInProject(LifeArea.PERSONAL, projectId, InvoiceStatus.PAID);
        saveInProject(LifeArea.PERSONAL, UUID.randomUUID(), InvoiceStatus.OPEN);
        saveInProject(LifeArea.PERSONAL, null, InvoiceStatus.OPEN);

        // when / then
        mockMvc.perform(get("/invoices").param("project", projectId.toString()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id")
                        .value(containsInAnyOrder(first.id().toString(), second.id().toString())))
                .andExpect(jsonPath("$.items[0].projectId").value(projectId.toString()))
                .andExpect(jsonPath("$.totalCount").value(2));
        mockMvc.perform(get("/invoices").param("project", projectId.toString()).param("status", "OPEN").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(first.id().toString())));
    }

    @Test
    void thatUpdatingaInvoiceWithAnActiveProjectOfTheAreaShouldResultIntoThatProject() throws Exception {
        // given
        var invoice = saveInProject(LifeArea.PERSONAL, null, InvoiceStatus.OPEN);
        var projectId = project(LifeArea.PERSONAL, ProjectStatus.ACTIVE);

        // when / then
        mockMvc.perform(update(invoice, projectId, 0))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.projectId").value(projectId.toString()))
                .andExpect(jsonPath("$.data.edited").value(true));
        assertThat(invoiceRepository.findById(invoice.id())).get().extracting(Invoice::projectId).isEqualTo(projectId);
    }

    @Test
    void thatUpdatingaInvoiceWithAnUnknownOrForeignOrInactiveProjectShouldResultIntoABadRequest() throws Exception {
        // given
        var invoice = saveInProject(LifeArea.PERSONAL, null, InvoiceStatus.OPEN);
        var projects = List.of(
                UUID.randomUUID(),
                project(LifeArea.WORK, ProjectStatus.ACTIVE),
                project(LifeArea.PERSONAL, ProjectStatus.ARCHIVED),
                project(LifeArea.PERSONAL, ProjectStatus.PROPOSED));

        // when / then
        for (var projectId : projects) {
            mockMvc.perform(update(invoice, projectId, 0)).andExpect(status().isBadRequest());
        }
        assertThat(invoiceRepository.findById(invoice.id())).get().extracting(Invoice::projectId).isNull();
    }

    @Test
    void thatUpdatingaInvoiceKeepsItsProjectEvenIfArchivedAndWithoutProjectIdRemovesIt() throws Exception {
        // given
        var projectId = project(LifeArea.PERSONAL, ProjectStatus.ARCHIVED);
        var invoice = saveInProject(LifeArea.PERSONAL, projectId, InvoiceStatus.OPEN);

        // when / then
        mockMvc.perform(update(invoice, projectId, 0))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.projectId").value(projectId.toString()));
        mockMvc.perform(update(invoice, null, 1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.projectId").doesNotExist());
    }

    private MockHttpServletRequestBuilder update(Invoice invoice, UUID projectId, long version) {
        var project = projectId == null ? "" : ", \"projectId\": \"" + projectId + "\"";
        return put("/invoices/{id}", invoice.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"issuer\": \"Pay the gas bill\", \"amount\": 42.5, \"currency\": \"EUR\", \"version\": " + version + project + "}");
    }

    private UUID project(LifeArea area, ProjectStatus status) {
        var projectId = UUID.randomUUID();
        projectProjectionRepository.save(new ProjectProjection(null, projectId, 0, area, status));
        return projectId;
    }

    private Invoice saveInProject(LifeArea area, UUID projectId, InvoiceStatus status) {
        return invoiceRepository.save(Invoice.builder()
                .source(InvoiceSource.CORE)
                .sourceId(UUID.randomUUID())
                .area(area)
                .projectId(projectId)
                .status(status)
                .issuer("Pay the gas bill")
                .amount(new java.math.BigDecimal("42.50"))
                .currency("EUR")
                .description("Before the end of the month")
                .paidDate(null)
                .edited(false)
                .build());
    }

    @Test
    void thatGettingInvoiceWithOriginShouldResultIntoItsOrigin() throws Exception {
        // given
        var saved = saveInProject(LifeArea.PERSONAL, null, InvoiceStatus.OPEN);
        var withOrigin = invoiceRepository.save(saved.toBuilder()
                .originSource(OriginSource.MAIL)
                .originFrom("Power company <billing@power.test>")
                .originSubject("Invoice 4711")
                .build());
        var withoutOrigin = saveInProject(LifeArea.PERSONAL, null, InvoiceStatus.OPEN);

        // when / then
        mockMvc.perform(get("/invoices/{id}", withOrigin.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.origin.source").value("MAIL"))
                .andExpect(jsonPath("$.data.origin.from").value("Power company <billing@power.test>"))
                .andExpect(jsonPath("$.data.origin.subject").value("Invoice 4711"));
        mockMvc.perform(get("/invoices/{id}", withoutOrigin.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.origin").doesNotExist());
    }

    @Test
    void thatARequestForwardedByTraefikFromTheOwnHttpsOriginShouldResultIntoNoCorsRejection() throws Exception {
        // given
        // Behind Traefik the service is called via http, while the browser sends its https origin.
        var request = post("/invoices/{id}/pay", UUID.randomUUID())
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
