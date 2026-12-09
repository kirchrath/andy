package de.kirchrath.andy.ask.inbound;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import de.kirchrath.andy.ask.dto.AskItemDto;
import de.kirchrath.andy.ask.dto.AskKindDto;
import de.kirchrath.andy.ask.dto.AskSearchDto;
import de.kirchrath.andy.ask.services.AskApplicationService;
import de.kirchrath.andy.platform.api.TenantContext;

/**
 * What the AI may look up to answer a question; one instance per question. Every call runs in the tenant of the question (the
 * AI calls from threads that have no tenant) and only reads. The number of calls and of hits is limited; the items the AI
 * saw are the sources of the answer.
 */
public class AskTools {

    private static final int TEXT_LENGTH = 600;

    private final UUID tenantId;
    private final TenantContext context;
    private final AskApplicationService service;
    private final ZoneId zone;
    private final int maxCalls;
    private final int maxResults;
    private final Set<UUID> sources = new LinkedHashSet<>();
    private int calls;

    public AskTools(UUID tenantId, TenantContext context, AskApplicationService service, ZoneId zone, int maxCalls, int maxResults) {
        this.tenantId = tenantId;
        this.context = context;
        this.service = service;
        this.zone = zone;
        this.maxCalls = maxCalls;
        this.maxResults = maxResults;
    }

    @Tool(description = "Searches the tasks, appointments, notes, contracts, invoices and projects. Returns the total number of hits "
            + "and the first ones, the earliest first. Leave a parameter empty if it should not restrict.")
    public String search(
            @ToolParam(description = "words that all occur in the title, the text or the tags", required = false) String text,
            @ToolParam(description = "comma-separated kinds: TASK, APPOINTMENT, NOTE, CONTRACT, INVOICE, PROJECT", required = false) String kinds,
            @ToolParam(description = "true: only current items (open tasks, scheduled appointments, active notes, active contracts, "
                    + "open invoices); false: only finished ones", required = false) Boolean active,
            @ToolParam(description = "first day, yyyy-MM-dd; due date of a task, beginning of an appointment, creation of a note, "
                    + "next cancellation of a contract, due date of an invoice", required = false) String from,
            @ToolParam(description = "last day, yyyy-MM-dd, included", required = false) String to,
            @ToolParam(description = "a tag", required = false) String tag,
            @ToolParam(description = "id of a project", required = false) String project) {
        return limited(() -> {
            var search = parse(text, kinds, active, from, to, tag, project);
            var items = context.callInTenant(tenantId, () -> service.search(search));
            return describe(items, true);
        });
    }

    @Tool(description = "Counts the items that match, like search, without listing them.")
    public String count(
            @ToolParam(description = "words that all occur in the title, the text or the tags", required = false) String text,
            @ToolParam(description = "comma-separated kinds: TASK, APPOINTMENT, NOTE, CONTRACT, INVOICE, PROJECT", required = false) String kinds,
            @ToolParam(description = "true: only current items; false: only finished ones", required = false) Boolean active,
            @ToolParam(description = "first day, yyyy-MM-dd", required = false) String from,
            @ToolParam(description = "last day, yyyy-MM-dd, included", required = false) String to,
            @ToolParam(description = "a tag", required = false) String tag,
            @ToolParam(description = "id of a project", required = false) String project) {
        return limited(() -> {
            var search = parse(text, kinds, active, from, to, tag, project);
            return "Count: " + context.callInTenant(tenantId, () -> service.search(search)).size();
        });
    }

    @Tool(description = "Returns the whole text of one item by its id.")
    public String item(@ToolParam(description = "the id of the item") String id) {
        return limited(() -> {
            var uuid = UUID.fromString(id.strip());
            var item = context.callInTenant(tenantId, () -> service.item(uuid));
            if (item == null) {
                return "There is no item with this id.";
            }
            sources.add(item.id());
            return line(item) + "\n" + item.body();
        });
    }

    @Tool(description = "Lists the projects with their ids.")
    public String projects() {
        return limited(() -> describe(context.callInTenant(tenantId, service::projects), false));
    }

    /** The ids of the items the AI looked at, in the order it saw them. */
    public synchronized List<UUID> sources() {
        return List.copyOf(sources);
    }

    private synchronized String limited(java.util.function.Supplier<String> work) {
        if (calls >= maxCalls) {
            return "The limit of " + maxCalls + " tool calls for one question is reached. Answer with what you know now.";
        }
        calls++;
        try {
            return work.get();
        } catch (IllegalArgumentException | DateTimeParseException e) {
            return "Invalid parameter: " + e.getMessage();
        }
    }

    private AskSearchDto parse(String text, String kinds, Boolean active, String from, String to, String tag, String project) {
        Set<AskKindDto> parsed = kinds == null || kinds.isBlank() ? null : Arrays.stream(kinds.split(","))
                .map(kind -> AskKindDto.valueOf(kind.strip().toUpperCase(Locale.ROOT))).collect(Collectors.toSet());
        OffsetDateTime start = blank(from) ? null : LocalDate.parse(from.strip()).atStartOfDay(zone).toOffsetDateTime();
        OffsetDateTime end = blank(to) ? null : LocalDate.parse(to.strip()).plusDays(1).atStartOfDay(zone).toOffsetDateTime();
        return new AskSearchDto(parsed, text, active, start, end, tag, blank(project) ? null : UUID.fromString(project.strip()));
    }

    private String describe(List<AskItemDto> items, boolean asSources) {
        var shown = items.stream().limit(maxResults).toList();
        if (asSources) {
            shown.forEach(item -> sources.add(item.id()));
        }
        var lines = new ArrayList<String>();
        lines.add("Hits: " + items.size() + (items.size() > shown.size() ? " (the first " + shown.size() + " are shown)" : ""));
        shown.forEach(item -> lines.add(line(item)));
        return String.join("\n", lines);
    }

    private String line(AskItemDto item) {
        var text = item.body().length() > TEXT_LENGTH ? item.body().substring(0, TEXT_LENGTH) + "..." : item.body();
        return "- id " + item.id() + " | " + item.kind() + " | " + item.title() + " | status " + item.status()
                + (item.startsAt() == null ? "" : " | at " + item.startsAt().atZoneSameInstant(zone).toLocalDateTime())
                + (item.tags().isEmpty() ? "" : " | tags " + String.join(",", item.tags()))
                + (item.projectId() == null ? "" : " | project " + item.projectId())
                + (text.isBlank() ? "" : " | " + text.replace('\n', ' '));
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
