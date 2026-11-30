package de.kirchrath.andy.core.inbound;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import de.kirchrath.andy.core.dto.AiSettingDataDto;
import de.kirchrath.andy.core.dto.AiSettingListDto;
import de.kirchrath.andy.core.dto.AiTestResultDto;
import de.kirchrath.andy.core.dto.LifeAreaDto;
import de.kirchrath.andy.core.services.AiSettingApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/** The AI settings the user makes in the local edition; the server edition configures the providers in the stack. */
@RestController
@RequestMapping("/settings/ai")
@ConditionalOnProperty(prefix = "andy", name = "mode", havingValue = "local")
@Tag(name = "AI settings")
public class AiSettingController {

    private static final String AREA = "/{area}";
    private static final String TEST = AREA + "/test";

    private final AiSettingApplicationService aiSettingApplicationService;

    public AiSettingController(AiSettingApplicationService aiSettingApplicationService) {
        this.aiSettingApplicationService = aiSettingApplicationService;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "listAiSettings",
            responses = {@ApiResponse(responseCode = "200"), @ApiResponse(responseCode = "401", content = @Content)})
    public AiSettingListDto listAiSettings() {
        return aiSettingApplicationService.findAiSettings();
    }

    @PutMapping(value = AREA, consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "saveAiSetting",
            responses = {
                @ApiResponse(responseCode = "204"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content)
            })
    public void saveAiSetting(@PathVariable("area") LifeAreaDto area, @Valid @RequestBody AiSettingDataDto data) {
        aiSettingApplicationService.saveAiSetting(area, data);
    }

    @PostMapping(value = TEST, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "testAiSetting",
            responses = {@ApiResponse(responseCode = "200"), @ApiResponse(responseCode = "401", content = @Content)})
    public AiTestResultDto testAiSetting(@PathVariable("area") LifeAreaDto area) {
        return aiSettingApplicationService.testAiSetting(area);
    }
}
