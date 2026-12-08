package de.kirchrath.andy.graph.inbound;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import de.kirchrath.andy.graph.dto.GraphDto;
import de.kirchrath.andy.graph.dto.NodeKindDto;
import de.kirchrath.andy.graph.services.GraphApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@RestController
@RequestMapping("/t/{tenantId}/graph")
@Tag(name = "Graph")
public class GraphController {

    public static final int MIN_LIMIT = 100;
    public static final int MAX_LIMIT = 100_000;
    public static final int DEFAULT_LIMIT = 1000;

    private final GraphApplicationService graphApplicationService;

    public GraphController(GraphApplicationService graphApplicationService) {
        this.graphApplicationService = graphApplicationService;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "getGraph",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content)
            })
    public GraphDto getGraph(
            @PathVariable UUID tenantId,
            @RequestParam(name = "kind", required = false, defaultValue = "") List<NodeKindDto> kinds,
            @RequestParam(name = "project", required = false) UUID project,
            @RequestParam(name = "tag", required = false) String tag,
            @RequestParam(name = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate from,
            @RequestParam(name = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(name = "all", defaultValue = "false") boolean all,
            @RequestParam(name = "limit", defaultValue = "" + DEFAULT_LIMIT) @Min(MIN_LIMIT) @Max(MAX_LIMIT)
                    int limit) {
        return graphApplicationService.graph(kinds, project, tag, from, to, all, limit);
    }

    @PostMapping("/rebuild")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "rebuildGraph",
            responses = {
                @ApiResponse(responseCode = "204", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public void rebuild(@PathVariable UUID tenantId) {
        graphApplicationService.rebuild();
    }
}
