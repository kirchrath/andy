package de.kirchrath.andy.project.inbound;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import de.kirchrath.andy.project.dto.LifeAreaDto;
import de.kirchrath.andy.project.dto.ProjectCreateDto;
import de.kirchrath.andy.project.dto.ProjectDto;
import de.kirchrath.andy.project.dto.ProjectListDto;
import de.kirchrath.andy.project.dto.ProjectStatusDto;
import de.kirchrath.andy.project.dto.ProjectUpdateDto;
import de.kirchrath.andy.project.dto.ResourceReferenceDto;
import de.kirchrath.andy.project.services.ProjectApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/projects")
@Tag(name = "Projects")
public class ProjectController {

    private static final String ID = "/{id}";
    private static final String AREA = "area";

    private final ProjectApplicationService projectApplicationService;

    public ProjectController(ProjectApplicationService projectApplicationService) {
        this.projectApplicationService = projectApplicationService;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "listProjects",
            parameters = {
                @Parameter(name = "page", in = ParameterIn.QUERY,
                        schema = @Schema(type = "integer", minimum = "0", defaultValue = "0")),
                @Parameter(name = "size", in = ParameterIn.QUERY, schema = @Schema(type = "integer", minimum = "1"))
            },
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content)
            })
    public ProjectListDto listProjects(
            @RequestParam(required = false) ProjectStatusDto status,
            @RequestParam(name = AREA, required = false, defaultValue = "") List<LifeAreaDto> areas,
            @Parameter(hidden = true) Pageable pageable) {
        return projectApplicationService.listProjects(status, areas, pageable);
    }

    @GetMapping(path = ID, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "getProject",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public ProjectDto getProject(@PathVariable UUID id) {
        return projectApplicationService.getProject(id);
    }

    @PutMapping(path = ID, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "updateProject",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content),
                @ApiResponse(responseCode = "409", content = @Content)
            })
    public ProjectDto updateProject(@PathVariable UUID id, @Valid @RequestBody ProjectUpdateDto update) {
        return projectApplicationService.updateProject(id, update);
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            operationId = "createProject",
            responses = {
                @ApiResponse(responseCode = "201"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "409", content = @Content)
            })
    public ResourceReferenceDto createProject(@Valid @RequestBody ProjectCreateDto create) {
        return projectApplicationService.createProject(create);
    }

    @PostMapping(path = ID + "/archive", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "archiveProject",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content),
                @ApiResponse(responseCode = "409", content = @Content)
            })
    public ProjectDto archiveProject(@PathVariable UUID id) {
        return projectApplicationService.archiveProject(id);
    }

    @PostMapping(path = ID + "/reactivate", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "reactivateProject",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content),
                @ApiResponse(responseCode = "409", content = @Content)
            })
    public ProjectDto reactivateProject(@PathVariable UUID id) {
        return projectApplicationService.reactivateProject(id);
    }

    @PostMapping(path = ID + "/confirm", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "confirmProject",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content),
                @ApiResponse(responseCode = "409", content = @Content)
            })
    public ProjectDto confirmProject(@PathVariable UUID id) {
        return projectApplicationService.confirmProject(id);
    }

    @PostMapping(path = ID + "/reject", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "rejectProject",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content),
                @ApiResponse(responseCode = "409", content = @Content)
            })
    public ProjectDto rejectProject(@PathVariable UUID id) {
        return projectApplicationService.rejectProject(id);
    }
}
