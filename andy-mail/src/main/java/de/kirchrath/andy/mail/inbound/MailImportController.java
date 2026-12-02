package de.kirchrath.andy.mail.inbound;

import java.io.IOException;
import java.util.List;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import de.kirchrath.andy.mail.dto.LifeAreaDto;
import de.kirchrath.andy.mail.dto.MailImportResultDto;
import de.kirchrath.andy.mail.dto.UploadedMailFileDto;
import de.kirchrath.andy.mail.services.MailApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Takes over email files (.eml, .msg) that the user drops into the user interface of the local edition. */
@RestController
@RequestMapping("/emails")
@ConditionalOnProperty(prefix = "andy", name = "mode", havingValue = "local")
@Tag(name = "Email import")
public class MailImportController {

    private final MailApplicationService mailApplicationService;

    public MailImportController(MailApplicationService mailApplicationService) {
        this.mailApplicationService = mailApplicationService;
    }

    @PostMapping(
            path = "/files",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "importEmailFiles",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "413", content = @Content)
            })
    public MailImportResultDto importEmailFiles(
            @RequestParam("files") List<MultipartFile> files, @RequestParam("area") LifeAreaDto area)
            throws IOException {
        var uploads = new java.util.ArrayList<UploadedMailFileDto>();
        for (var file : files) {
            uploads.add(new UploadedMailFileDto(file.getOriginalFilename(), file.getBytes()));
        }
        return mailApplicationService.importFiles(List.copyOf(uploads), area);
    }
}
