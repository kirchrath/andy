package de.kirchrath.andy.kafka.inbound;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import de.kirchrath.andy.kafka.dto.ClusterDto;
import de.kirchrath.andy.kafka.dto.ClusterEnabledDto;
import de.kirchrath.andy.kafka.dto.ClusterListDto;
import de.kirchrath.andy.kafka.services.ClusterApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/clusters")
@Tag(name = "Clusters")
public class ClusterController {

    private final ClusterApplicationService clusterApplicationService;

    public ClusterController(ClusterApplicationService clusterApplicationService) {
        this.clusterApplicationService = clusterApplicationService;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "listClusters",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content)
            })
    public ClusterListDto listClusters() {
        return clusterApplicationService.listClusters();
    }

    @PutMapping(
            path = "/{name}/enabled",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "changeClusterEnabled",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public ClusterDto changeClusterEnabled(@PathVariable String name, @RequestBody ClusterEnabledDto enabled) {
        return clusterApplicationService.changeEnabled(name, enabled.enabled());
    }
}
