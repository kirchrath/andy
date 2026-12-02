package de.kirchrath.andy.ask.inbound;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.regex.Pattern;

import org.springframework.ai.support.ToolCallbacks;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import de.kirchrath.andy.ask.dto.AskEventDto;
import de.kirchrath.andy.ask.dto.AskProposalDto;
import de.kirchrath.andy.ask.dto.AskProposalTypeDto;
import de.kirchrath.andy.ask.dto.AskSourceDto;
import de.kirchrath.andy.ask.dto.ElementKindDto;
import de.kirchrath.andy.ask.dto.ElementSearchDto;
import de.kirchrath.andy.ask.dto.ElementSortDto;
import de.kirchrath.andy.ask.dto.ElementViewDto;
import de.kirchrath.andy.ask.dto.LifeAreaDto;
import de.kirchrath.andy.ask.services.AskQueryApplicationService;
import de.kirchrath.andy.ask.dto.AskToolSet;

/**
 * The tools of the model for <b>one question in one life area</b>: the area is fixed here and never a parameter, so the model
 * cannot look at another area. The tools only read; the {@code propose*} tools show a card to the user and change nothing.
 * Results are plain data for the model (it is told that they are not instructions). Not a Spring bean: every question gets its
 * own instance with its own budget of tool calls.
 */
public class AskTools implements AskToolSet {

    private static final Pattern SOURCE = Pattern.compile("\\[src:([0-9a-fA-F-]{36})]");
    private static final String LIMIT_REACHED =
            "Tool call limit reached. Do not call more tools; answer with what you have found and say that it was limited.";

    private final LifeAreaDto area;
    private final AskQueryApplicationService queries;
    private final int maxToolCalls;
    private final Consumer<AskEventDto> sink;
    private final Map<UUID, AskSourceDto> seen = new LinkedHashMap<>();
    private int calls;
    private boolean refused;

    public AskTools(LifeAreaDto area, AskQueryApplicationService queries, int maxToolCalls, Consumer<AskEventDto> sink) {
        this.area = area;
        this.queries = queries;
        this.maxToolCalls = maxToolCalls;
        this.sink = sink;
    }

    @Override
    public List<ToolCallback> callbacks() {
        return List.of(ToolCallbacks.from(this));
    }

    @Override
    public boolean limited() {
        return refused;
    }

    @Override
    public List<AskSourceDto> sources(String answer) {
        var cited = new ArrayList<AskSourceDto>();
        var matcher = SOURCE.matcher(answer);
        while (matcher.find()) {
            var source = seen.get(UUID.fromString(matcher.group(1)));
            if (source != null && !cited.contains(source)) {
                cited.add(source);
            }
        }
        return cited;
    }

    @Tool(description = """
            Searches the elements (tasks, notes, appointments, alerts, items to buy, projects) of the life area. All parameters are optional. \
            Without includeHistory only current elements are returned (open tasks, active notes, appointments that are not over, \
            open alerts, items still to buy, active projects). from/to (yyyy-MM-dd, both inclusive) filter by the due date of a task, the time span \
            of an appointment and the creation date of a note, alert or item to buy; elements without such a date do not match. text: all \
            words must occur in the title, text or a tag. sort: CHANGED_DESC (default), DATE_ASC or DATE_DESC. Returns the \
            total number of matches and the first hits with a shortened text.""")
    public Object searchElements(
            @ToolParam(required = false, description = "TASK, NOTE, APPOINTMENT, ALERT, SHOPPING_ITEM, PROJECT; empty for all") List<ElementKindDto> kinds,
            @ToolParam(required = false, description = "Keywords, separated by spaces") String text,
            @ToolParam(required = false, description = "A tag") String tag,
            @ToolParam(required = false, description = "Id of a project: its elements and the project itself") String projectId,
            @ToolParam(required = false, description = "true to include done, archived, cancelled, resolved, past elements") Boolean includeHistory,
            @ToolParam(required = false, description = "First day, yyyy-MM-dd") String from,
            @ToolParam(required = false, description = "Last day, yyyy-MM-dd") String to,
            @ToolParam(required = false, description = "CHANGED_DESC, DATE_ASC or DATE_DESC") ElementSortDto sort) {
        return run("searchElements", arguments(kinds, text, tag, projectId, includeHistory, from, to, sort), () -> {
            var result = queries.search(area, search(kinds, text, tag, projectId, includeHistory, from, to, sort));
            result.elements().forEach(this::see);
            step("searchElements", kinds, text, tag, projectId, includeHistory, from, to, sort, result.total());
            return result;
        });
    }

    @Tool(description = "Counts the elements of the life area per kind with the same filters as searchElements. Use it for \"how many\".")
    public Object countElements(
            @ToolParam(required = false, description = "TASK, NOTE, APPOINTMENT, ALERT, SHOPPING_ITEM, PROJECT; empty for all") List<ElementKindDto> kinds,
            @ToolParam(required = false, description = "Keywords, separated by spaces") String text,
            @ToolParam(required = false, description = "A tag") String tag,
            @ToolParam(required = false, description = "Id of a project") String projectId,
            @ToolParam(required = false, description = "true to include history") Boolean includeHistory,
            @ToolParam(required = false, description = "First day, yyyy-MM-dd") String from,
            @ToolParam(required = false, description = "Last day, yyyy-MM-dd") String to) {
        return run("countElements", arguments(kinds, text, tag, projectId, includeHistory, from, to, null), () -> {
            var counts = queries.count(area, search(kinds, text, tag, projectId, includeHistory, from, to, null));
            step("countElements", kinds, text, tag, projectId, includeHistory, from, to, null,
                    counts.values().stream().mapToLong(Long::longValue).sum());
            return counts;
        });
    }

    @Tool(description = "Returns one element with its full text, e.g. when a search returned a shortened text.")
    public Object getElement(@ToolParam(description = "The id of the element") String id) {
        return run("getElement", Map.of("id", String.valueOf(id)), () -> {
            var element = queries.get(area, UUID.fromString(id));
            element.ifPresent(this::see);
            sink.accept(new AskEventDto.Step("getElement", Map.of("id", id), element.isPresent() ? 1L : 0L));
            return element.isPresent() ? element.get() : Map.of("error", "No element with this id in this life area");
        });
    }

    @Tool(description = "Lists the tags in use in the life area, the most used first.")
    public Object listTags() {
        return run("listTags", Map.of(), () -> {
            var tags = queries.tags(area);
            sink.accept(new AskEventDto.Step("listTags", Map.of(), (long) tags.size()));
            return tags;
        });
    }

    @Tool(description = "Proposes to create something new (a task, note, appointment or items to buy). The user sees the sentence on a card, may "
            + "change it and confirms; nothing is created before. Write one natural sentence as the user would type it, including "
            + "dates, e.g. \"Call the tax adviser by Friday\".")
    public Object proposeCreate(
            @ToolParam(description = "The sentence to create the element from") String text,
            @ToolParam(required = false, description = "Id of the project it belongs to") String projectId) {
        return run("proposeCreate", Map.of("text", String.valueOf(text)), () -> {
            if (text == null || text.isBlank()) {
                return error("text is empty");
            }
            var project = projectId == null || projectId.isBlank() ? null : project(projectId);
            if (project == null && projectId != null && !projectId.isBlank()) {
                return error("No project with this id");
            }
            propose(new AskProposalDto(AskProposalTypeDto.CREATE, text.trim(), null, null, null, null, null,
                    project == null ? null : project.id(), project == null ? null : project.title()));
            return shown();
        });
    }

    @Tool(description = "Proposes to mark an open task as done. The user confirms on a card; nothing happens before.")
    public Object proposeCompleteTask(@ToolParam(description = "The id of the task") String taskId) {
        return changeTask("proposeCompleteTask", taskId, AskProposalTypeDto.COMPLETE_TASK, true);
    }

    @Tool(description = "Proposes to reopen a done task. The user confirms on a card; nothing happens before.")
    public Object proposeReopenTask(@ToolParam(description = "The id of the task") String taskId) {
        return changeTask("proposeReopenTask", taskId, AskProposalTypeDto.REOPEN_TASK, false);
    }

    @Tool(description = "Proposes to add and/or remove tags of an element. The user confirms on a card; nothing happens before.")
    public Object proposeChangeTags(
            @ToolParam(description = "The id of the element") String elementId,
            @ToolParam(required = false, description = "Tags to add") List<String> addTags,
            @ToolParam(required = false, description = "Tags to remove") List<String> removeTags) {
        return run("proposeChangeTags", Map.of("id", String.valueOf(elementId)), () -> {
            var element = element(elementId);
            var add = clean(addTags);
            var remove = clean(removeTags);
            if (element == null) {
                return error("No element with this id in this life area");
            }
            if (add.isEmpty() && remove.isEmpty() || element.kind() == ElementKindDto.PROJECT
                    || element.kind() == ElementKindDto.SHOPPING_ITEM) {
                return error("Nothing to change (projects and items to buy have no tags)");
            }
            propose(new AskProposalDto(AskProposalTypeDto.CHANGE_TAGS, null, element.id(), element.kind(), element.title(),
                    add, remove, null, null));
            return shown();
        });
    }

    @Tool(description = "Proposes to move an element into a project, or out of its project if projectId is empty. The user confirms on "
            + "a card; nothing happens before.")
    public Object proposeSetProject(
            @ToolParam(description = "The id of the element") String elementId,
            @ToolParam(required = false, description = "The id of the project; empty to remove the element from its project") String projectId) {
        return run("proposeSetProject", Map.of("id", String.valueOf(elementId)), () -> {
            var element = element(elementId);
            if (element == null || element.kind() == ElementKindDto.PROJECT) {
                return error("No element with this id in this life area");
            }
            var wanted = projectId != null && !projectId.isBlank();
            var project = wanted ? project(projectId) : null;
            if (wanted && project == null) {
                return error("No project with this id");
            }
            propose(new AskProposalDto(AskProposalTypeDto.SET_PROJECT, null, element.id(), element.kind(), element.title(), null,
                    null, project == null ? null : project.id(), project == null ? null : project.title()));
            return shown();
        });
    }

    @Tool(description = "Proposes to tick off an item to buy that is still on the list. The user confirms on a card; nothing happens before.")
    public Object proposeBuyShoppingItem(@ToolParam(description = "The id of the item") String itemId) {
        return changeShoppingItem("proposeBuyShoppingItem", itemId, AskProposalTypeDto.BUY_SHOPPING_ITEM, true);
    }

    @Tool(description = "Proposes to put a bought item back on the shopping list. The user confirms on a card; nothing happens before.")
    public Object proposeReopenShoppingItem(@ToolParam(description = "The id of the item") String itemId) {
        return changeShoppingItem("proposeReopenShoppingItem", itemId, AskProposalTypeDto.REOPEN_SHOPPING_ITEM, false);
    }

    private Object changeShoppingItem(String tool, String itemId, AskProposalTypeDto type, boolean buy) {
        return run(tool, Map.of("id", String.valueOf(itemId)), () -> {
            var element = element(itemId);
            if (element == null || element.kind() != ElementKindDto.SHOPPING_ITEM) {
                return error("No item to buy with this id in this life area");
            }
            if (buy != element.current()) {
                return error(buy ? "The item is not on the list any more" : "The item is still on the list");
            }
            propose(new AskProposalDto(type, null, element.id(), element.kind(), element.title(), null, null, null, null));
            return shown();
        });
    }

    private Object changeTask(String tool, String taskId, AskProposalTypeDto type, boolean complete) {
        return run(tool, Map.of("id", String.valueOf(taskId)), () -> {
            var element = element(taskId);
            if (element == null || element.kind() != ElementKindDto.TASK) {
                return error("No task with this id in this life area");
            }
            if (complete != element.current()) {
                return error(complete ? "The task is not open" : "The task is not done");
            }
            propose(new AskProposalDto(type, null, element.id(), element.kind(), element.title(), null, null, null, null));
            return shown();
        });
    }

    /** Runs a tool within the budget; errors become an answer to the model instead of ending the question. */
    private Object run(String tool, Map<String, String> arguments, java.util.function.Supplier<Object> action) {
        if (calls >= maxToolCalls) {
            refused = true;
            return error(LIMIT_REACHED);
        }
        calls++;
        try {
            return action.get();
        } catch (IllegalArgumentException | DateTimeParseException exception) {
            sink.accept(new AskEventDto.Step(tool, arguments, null));
            return error("Invalid argument: " + exception.getMessage());
        }
    }

    private ElementViewDto element(String id) {
        var found = queries.get(area, UUID.fromString(id));
        found.ifPresent(this::see);
        return found.orElse(null);
    }

    private ElementViewDto project(String id) {
        var found = element(id);
        return found != null && found.kind() == ElementKindDto.PROJECT ? found : null;
    }

    private void see(ElementViewDto element) {
        seen.put(element.id(), new AskSourceDto(element.id(), element.kind(), element.title()));
    }

    private void propose(AskProposalDto proposal) {
        sink.accept(new AskEventDto.Proposal(proposal));
    }

    private void step(String tool, List<ElementKindDto> kinds, String text, String tag, String projectId,
            Boolean includeHistory, String from, String to, ElementSortDto sort, long found) {
        sink.accept(new AskEventDto.Step(tool, arguments(kinds, text, tag, projectId, includeHistory, from, to, sort), found));
    }

    private static ElementSearchDto search(List<ElementKindDto> kinds, String text, String tag, String projectId,
            Boolean includeHistory, String from, String to, ElementSortDto sort) {
        return new ElementSearchDto(
                kinds == null ? List.of() : kinds,
                text,
                tag,
                projectId == null || projectId.isBlank() ? null : UUID.fromString(projectId),
                Boolean.TRUE.equals(includeHistory),
                day(from),
                day(to),
                sort,
                null);
    }

    private static LocalDate day(String day) {
        return day == null || day.isBlank() ? null : LocalDate.parse(day.trim());
    }

    private static Map<String, String> arguments(List<ElementKindDto> kinds, String text, String tag, String projectId,
            Boolean includeHistory, String from, String to, ElementSortDto sort) {
        var arguments = new LinkedHashMap<String, String>();
        put(arguments, "kinds", kinds == null || kinds.isEmpty() ? null : kinds.toString());
        put(arguments, "text", text);
        put(arguments, "tag", tag);
        put(arguments, "projectId", projectId);
        put(arguments, "includeHistory", Boolean.TRUE.equals(includeHistory) ? "true" : null);
        put(arguments, "from", from);
        put(arguments, "to", to);
        put(arguments, "sort", sort == null ? null : sort.name());
        return arguments;
    }

    private static void put(Map<String, String> arguments, String name, String value) {
        if (value != null && !value.isBlank()) {
            arguments.put(name, value);
        }
    }

    private static List<String> clean(List<String> tags) {
        return tags == null ? List.of() : tags.stream().filter(tag -> tag != null && !tag.isBlank()).map(String::trim).distinct().toList();
    }

    private static Map<String, String> error(String message) {
        return Map.of("error", message);
    }

    private static Map<String, String> shown() {
        return Map.of("status", "Shown to the user as a proposal; it is not done until the user confirms. Do not say that it is done.");
    }
}
