package de.kirchrath.andy.ask.inbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.tool.ToolCallback;

import de.kirchrath.andy.ask.dto.AskEventDto;
import de.kirchrath.andy.ask.dto.AskProposalDto;
import de.kirchrath.andy.ask.dto.AskProposalTypeDto;
import de.kirchrath.andy.ask.dto.AskSourceDto;
import de.kirchrath.andy.ask.dto.ElementKindDto;
import de.kirchrath.andy.ask.dto.ElementSearchDto;
import de.kirchrath.andy.ask.dto.ElementSearchResultDto;
import de.kirchrath.andy.ask.dto.ElementSortDto;
import de.kirchrath.andy.ask.dto.ElementViewDto;
import de.kirchrath.andy.ask.dto.LifeAreaDto;
import de.kirchrath.andy.ask.services.AskQueryApplicationService;

class AskToolsTest {

    private final AskQueryApplicationService queries = mock(AskQueryApplicationService.class);
    private final List<AskEventDto> events = new ArrayList<>();
    private final AskTools tools = new AskTools(LifeAreaDto.WORK, queries, 100, events::add);

    private static ElementViewDto view(ElementKindDto kind, String title, boolean current) {
        return new ElementViewDto(UUID.randomUUID(), kind, title, null, null, current ? "OPEN" : "DONE", current, null, null,
                null, null, null, null, null, null, null, null);
    }

    private ElementViewDto exists(ElementKindDto kind, String title, boolean current) {
        var element = view(kind, title, current);
        when(queries.get(LifeAreaDto.WORK, element.id())).thenReturn(Optional.of(element));
        return element;
    }

    @Test
    void givenSearchArguments_whenSearching_thenTheyReachTheQueryInTheFixedAreaAndTheStepIsReported() {
        // given
        var task = view(ElementKindDto.TASK, "Pay", true);
        when(queries.search(any(), any())).thenReturn(new ElementSearchResultDto(7, true, List.of(task)));
        var project = UUID.randomUUID();

        // when
        var result = tools.searchElements(List.of(ElementKindDto.TASK), "bill", "tax", project.toString(), true, "2026-12-07",
                "2026-12-13", ElementSortDto.DATE_ASC);

        // then
        var search = ArgumentCaptor.forClass(ElementSearchDto.class);
        verify(queries).search(eq(LifeAreaDto.WORK), search.capture());
        assertThat(search.getValue()).isEqualTo(new ElementSearchDto(List.of(ElementKindDto.TASK), "bill", "tax", project, true,
                LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 13), ElementSortDto.DATE_ASC, null));
        assertThat(result).isEqualTo(new ElementSearchResultDto(7, true, List.of(task)));
        assertThat(events).singleElement().isInstanceOf(AskEventDto.Step.class);
        var step = (AskEventDto.Step) events.getFirst();
        assertThat(step.tool()).isEqualTo("searchElements");
        assertThat(step.found()).isEqualTo(7);
        assertThat(step.arguments()).containsEntry("text", "bill").containsEntry("includeHistory", "true")
                .containsEntry("sort", "DATE_ASC").containsEntry("kinds", "[TASK]");
    }

    @Test
    void givenNoArguments_whenSearching_thenEverythingCurrentIsSearched() {
        // given
        when(queries.search(any(), any())).thenReturn(new ElementSearchResultDto(0, false, List.of()));

        // when
        tools.searchElements(null, " ", null, "", null, "", null, null);

        // then
        var search = ArgumentCaptor.forClass(ElementSearchDto.class);
        verify(queries).search(eq(LifeAreaDto.WORK), search.capture());
        assertThat(search.getValue()).isEqualTo(new ElementSearchDto(List.of(), " ", null, null, false, null, null, null, null));
        assertThat(((AskEventDto.Step) events.getFirst()).arguments()).isEmpty();
    }

    @Test
    void givenAMalformedArgument_whenSearching_thenTheModelGetsAnErrorAndTheCallCounts() {
        // when
        var result = tools.searchElements(null, null, null, "not-a-uuid", null, null, null, null);
        var badDay = tools.searchElements(null, null, null, null, null, "tomorrow", null, null);

        // then
        assertThat(result).isInstanceOf(Map.class);
        assertThat(((Map<?, ?>) result).get("error").toString()).startsWith("Invalid argument");
        assertThat(((Map<?, ?>) badDay).get("error").toString()).startsWith("Invalid argument");
        verify(queries, never()).search(any(), any());
        assertThat(events).hasSize(2).allMatch(event -> event instanceof AskEventDto.Step step && step.found() == null);
    }

    @Test
    void givenCounts_whenCounting_thenTheStepReportsTheSum() {
        // given
        when(queries.count(eq(LifeAreaDto.WORK), any()))
                .thenReturn(Map.of(ElementKindDto.TASK, 3L, ElementKindDto.NOTE, 4L));

        // when
        var result = tools.countElements(List.of(), null, null, null, false, null, null);

        // then
        assertThat(result).isEqualTo(Map.of(ElementKindDto.TASK, 3L, ElementKindDto.NOTE, 4L));
        assertThat(((AskEventDto.Step) events.getFirst()).found()).isEqualTo(7);
    }

    @Test
    void givenAnElement_whenGettingIt_thenItIsReturnedAndOtherIdsAreReportedAsMissing() {
        // given
        var note = exists(ElementKindDto.NOTE, "Idea", true);

        // when
        var found = tools.getElement(note.id().toString());
        var missing = tools.getElement(UUID.randomUUID().toString());

        // then
        assertThat(found).isEqualTo(note);
        assertThat(((Map<?, ?>) missing).get("error")).isEqualTo("No element with this id in this life area");
        assertThat(events).extracting(event -> ((AskEventDto.Step) event).found()).containsExactly(1L, 0L);
    }

    @Test
    void givenTags_whenListingThem_thenTheStepReportsTheirNumber() {
        // given
        when(queries.tags(LifeAreaDto.WORK)).thenReturn(List.of("tax", "home"));

        // when / then
        assertThat(tools.listTags()).isEqualTo(List.of("tax", "home"));
        assertThat(((AskEventDto.Step) events.getFirst()).found()).isEqualTo(2);
    }

    @Test
    void givenTheBudgetIsUsedUp_whenCallingAgain_thenTheCallIsRefusedAndTheQuestionIsMarkedAsLimited() {
        // given
        var limited = new AskTools(LifeAreaDto.WORK, queries, 3, events::add);
        when(queries.tags(LifeAreaDto.WORK)).thenReturn(List.of());
        limited.listTags();
        limited.listTags();
        limited.listTags();
        assertThat(limited.limited()).isFalse();

        // when
        var refused = limited.listTags();

        // then
        assertThat(((Map<?, ?>) refused).get("error").toString()).contains("limit reached");
        assertThat(limited.limited()).isTrue();
        verify(queries, org.mockito.Mockito.times(3)).tags(LifeAreaDto.WORK);
    }

    @Test
    void givenElementsSeen_whenAnAnswerCitesThem_thenOnlyTheSeenOnesAreSourcesOnce() {
        // given
        var task = exists(ElementKindDto.TASK, "Pay", true);
        var note = view(ElementKindDto.NOTE, "Idea", true);
        when(queries.search(any(), any())).thenReturn(new ElementSearchResultDto(1, false, List.of(note)));
        tools.getElement(task.id().toString());
        tools.searchElements(null, null, null, null, null, null, null, null);

        // when
        var sources = tools.sources("A [src:" + task.id() + "] B [src:" + task.id() + "] [src:" + note.id() + "] [src:"
                + UUID.randomUUID() + "] [src:broken]");

        // then
        assertThat(sources).containsExactly(
                new AskSourceDto(task.id(), ElementKindDto.TASK, "Pay"), new AskSourceDto(note.id(), ElementKindDto.NOTE, "Idea"));
    }

    @Test
    void givenAProject_whenProposingToCreate_thenTheCardCarriesTheSentenceAndTheProject() {
        // given
        var project = exists(ElementKindDto.PROJECT, "Move", true);

        // when
        var result = tools.proposeCreate(" Call the tax adviser ", project.id().toString());
        var without = tools.proposeCreate("Buy milk", null);

        // then
        assertThat(((Map<?, ?>) result).get("status").toString()).contains("not done until the user confirms");
        assertThat(proposals()).containsExactly(
                new AskProposalDto(AskProposalTypeDto.CREATE, "Call the tax adviser", null, null, null, null, null,
                        project.id(), "Move"),
                new AskProposalDto(AskProposalTypeDto.CREATE, "Buy milk", null, null, null, null, null, null, null));
        assertThat(without).isNotNull();
    }

    @Test
    void givenInvalidInput_whenProposingToCreate_thenNoCardIsShown() {
        // given
        var note = exists(ElementKindDto.NOTE, "Idea", true);

        // when
        var blank = tools.proposeCreate(" ", null);
        var noText = tools.proposeCreate(null, null);
        var unknownProject = tools.proposeCreate("Buy milk", UUID.randomUUID().toString());
        var notAProject = tools.proposeCreate("Buy milk", note.id().toString());

        // then
        assertThat(((Map<?, ?>) blank).get("error")).isEqualTo("text is empty");
        assertThat(((Map<?, ?>) noText).get("error")).isEqualTo("text is empty");
        assertThat(((Map<?, ?>) unknownProject).get("error")).isEqualTo("No project with this id");
        assertThat(((Map<?, ?>) notAProject).get("error")).isEqualTo("No project with this id");
        assertThat(proposals()).isEmpty();
    }

    @Test
    void givenTasks_whenProposingToCompleteOrReopen_thenOnlyTheMatchingStateIsAccepted() {
        // given
        var open = exists(ElementKindDto.TASK, "Open", true);
        var done = exists(ElementKindDto.TASK, "Done", false);
        var note = exists(ElementKindDto.NOTE, "Idea", true);

        // when
        var complete = tools.proposeCompleteTask(open.id().toString());
        var completeDone = tools.proposeCompleteTask(done.id().toString());
        var reopen = tools.proposeReopenTask(done.id().toString());
        var reopenOpen = tools.proposeReopenTask(open.id().toString());
        var notATask = tools.proposeCompleteTask(note.id().toString());
        var missing = tools.proposeReopenTask(UUID.randomUUID().toString());

        // then
        assertThat(proposals()).containsExactly(
                new AskProposalDto(AskProposalTypeDto.COMPLETE_TASK, null, open.id(), ElementKindDto.TASK, "Open", null, null, null, null),
                new AskProposalDto(AskProposalTypeDto.REOPEN_TASK, null, done.id(), ElementKindDto.TASK, "Done", null, null, null, null));
        assertThat(complete).isNotNull();
        assertThat(reopen).isNotNull();
        assertThat(((Map<?, ?>) completeDone).get("error")).isEqualTo("The task is not open");
        assertThat(((Map<?, ?>) reopenOpen).get("error")).isEqualTo("The task is not done");
        assertThat(((Map<?, ?>) notATask).get("error")).isEqualTo("No task with this id in this life area");
        assertThat(((Map<?, ?>) missing).get("error")).isEqualTo("No task with this id in this life area");
    }

    @Test
    void givenItemsToBuy_whenProposingToBuyOrReopen_thenOnlyTheMatchingStateIsAccepted() {
        // given
        var open = exists(ElementKindDto.SHOPPING_ITEM, "Milk", true);
        var bought = exists(ElementKindDto.SHOPPING_ITEM, "Bread", false);
        var task = exists(ElementKindDto.TASK, "Pay", true);

        // when
        var buy = tools.proposeBuyShoppingItem(open.id().toString());
        var buyBought = tools.proposeBuyShoppingItem(bought.id().toString());
        var reopen = tools.proposeReopenShoppingItem(bought.id().toString());
        var reopenOpen = tools.proposeReopenShoppingItem(open.id().toString());
        var notAnItem = tools.proposeBuyShoppingItem(task.id().toString());
        var missing = tools.proposeReopenShoppingItem(UUID.randomUUID().toString());

        // then
        assertThat(proposals()).containsExactly(
                new AskProposalDto(AskProposalTypeDto.BUY_SHOPPING_ITEM, null, open.id(), ElementKindDto.SHOPPING_ITEM, "Milk", null, null, null, null),
                new AskProposalDto(AskProposalTypeDto.REOPEN_SHOPPING_ITEM, null, bought.id(), ElementKindDto.SHOPPING_ITEM, "Bread", null, null, null, null));
        assertThat(buy).isNotNull();
        assertThat(reopen).isNotNull();
        assertThat(((Map<?, ?>) buyBought).get("error")).isEqualTo("The item is not on the list any more");
        assertThat(((Map<?, ?>) reopenOpen).get("error")).isEqualTo("The item is still on the list");
        assertThat(((Map<?, ?>) notAnItem).get("error")).isEqualTo("No item to buy with this id in this life area");
        assertThat(((Map<?, ?>) missing).get("error")).isEqualTo("No item to buy with this id in this life area");
    }

    @Test
    void givenAnItemToBuy_whenProposingToChangeTags_thenItHasNoTags() {
        // given
        var item = exists(ElementKindDto.SHOPPING_ITEM, "Milk", true);

        // when
        var result = tools.proposeChangeTags(item.id().toString(), List.of("x"), null);

        // then
        assertThat(((Map<?, ?>) result).get("error")).isEqualTo("Nothing to change (projects and items to buy have no tags)");
        assertThat(proposals()).isEmpty();
    }

    @Test
    void givenElements_whenProposingToChangeTags_thenTheCardNamesTheTagsToAddAndToRemove() {
        // given
        var note = exists(ElementKindDto.NOTE, "Idea", true);
        var project = exists(ElementKindDto.PROJECT, "Move", true);

        // when
        var changed = tools.proposeChangeTags(note.id().toString(), java.util.Arrays.asList("tax", " ", "tax", null), List.of("old"));
        var nothing = tools.proposeChangeTags(note.id().toString(), null, null);
        var ofProject = tools.proposeChangeTags(project.id().toString(), List.of("x"), null);
        var missing = tools.proposeChangeTags(UUID.randomUUID().toString(), List.of("x"), null);

        // then
        assertThat(proposals()).containsExactly(new AskProposalDto(AskProposalTypeDto.CHANGE_TAGS, null, note.id(),
                ElementKindDto.NOTE, "Idea", List.of("tax"), List.of("old"), null, null));
        assertThat(changed).isNotNull();
        assertThat(((Map<?, ?>) nothing).get("error").toString()).startsWith("Nothing to change");
        assertThat(((Map<?, ?>) ofProject).get("error").toString()).startsWith("Nothing to change");
        assertThat(((Map<?, ?>) missing).get("error")).isEqualTo("No element with this id in this life area");
    }

    @Test
    void givenElements_whenProposingAProject_thenTheCardNamesItAndNoProjectMeansRemoval() {
        // given
        var task = exists(ElementKindDto.TASK, "Pay", true);
        var project = exists(ElementKindDto.PROJECT, "Move", true);
        var note = exists(ElementKindDto.NOTE, "Idea", true);

        // when
        var moved = tools.proposeSetProject(task.id().toString(), project.id().toString());
        var removed = tools.proposeSetProject(task.id().toString(), null);
        var unknownProject = tools.proposeSetProject(task.id().toString(), UUID.randomUUID().toString());
        var notAProject = tools.proposeSetProject(task.id().toString(), note.id().toString());
        var ofProject = tools.proposeSetProject(project.id().toString(), null);
        var missing = tools.proposeSetProject(UUID.randomUUID().toString(), null);

        // then
        assertThat(proposals()).containsExactly(
                new AskProposalDto(AskProposalTypeDto.SET_PROJECT, null, task.id(), ElementKindDto.TASK, "Pay", null, null,
                        project.id(), "Move"),
                new AskProposalDto(AskProposalTypeDto.SET_PROJECT, null, task.id(), ElementKindDto.TASK, "Pay", null, null,
                        null, null));
        assertThat(moved).isNotNull();
        assertThat(removed).isNotNull();
        assertThat(((Map<?, ?>) unknownProject).get("error")).isEqualTo("No project with this id");
        assertThat(((Map<?, ?>) notAProject).get("error")).isEqualTo("No project with this id");
        assertThat(((Map<?, ?>) ofProject).get("error")).isEqualTo("No element with this id in this life area");
        assertThat(((Map<?, ?>) missing).get("error")).isEqualTo("No element with this id in this life area");
    }

    @Test
    void givenTheToolSet_whenAskingForCallbacks_thenEveryToolIsOfferedAndNoneTakesAnArea() {
        // when
        var callbacks = tools.callbacks();

        // then
        assertThat(callbacks).extracting(callback -> callback.getToolDefinition().name()).containsExactlyInAnyOrder(
                "searchElements", "countElements", "getElement", "listTags", "proposeCreate", "proposeCompleteTask",
                "proposeReopenTask", "proposeBuyShoppingItem", "proposeReopenShoppingItem", "proposeChangeTags",
                "proposeSetProject");
        assertThat(callbacks).extracting(ToolCallback::getToolDefinition)
                .allSatisfy(definition -> assertThat(definition.inputSchema().toLowerCase()).doesNotContain("area"));
    }

    private List<AskProposalDto> proposals() {
        return events.stream().filter(AskEventDto.Proposal.class::isInstance)
                .map(event -> ((AskEventDto.Proposal) event).proposal()).toList();
    }
}
