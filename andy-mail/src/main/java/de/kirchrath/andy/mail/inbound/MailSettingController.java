package de.kirchrath.andy.mail.inbound;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import de.kirchrath.andy.mail.dto.MailAccountSettingDataDto;
import de.kirchrath.andy.mail.dto.MailDirectorySettingDataDto;
import de.kirchrath.andy.mail.dto.MailSettingListDto;
import de.kirchrath.andy.mail.dto.MailTestResultDto;
import de.kirchrath.andy.mail.services.MailSettingApplicationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;

/** The email settings the user makes in the local edition; the server edition configures the accounts in the stack. */
@RestController
@RequestMapping("/settings/mail")
@ConditionalOnProperty(prefix = "andy", name = "mode", havingValue = "local")
public class MailSettingController {

    /** Names are used in the name of the secret of the password, so they are short and plain. */
    private static final String NAME = "[A-Za-z0-9_-]{1,50}";
    private static final String ACCOUNT = "/accounts/{name}";
    private static final String DIRECTORY = "/directories/{name}";

    private final MailSettingApplicationService mailSettingApplicationService;

    public MailSettingController(MailSettingApplicationService mailSettingApplicationService) {
        this.mailSettingApplicationService = mailSettingApplicationService;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public MailSettingListDto listMailSettings() {
        return mailSettingApplicationService.findMailSettings();
    }

    @PutMapping(value = ACCOUNT, consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void saveAccount(
            @PathVariable("name") @Pattern(regexp = NAME) String name,
            @Valid @RequestBody MailAccountSettingDataDto data) {
        mailSettingApplicationService.saveAccount(name, data);
    }

    @DeleteMapping(ACCOUNT)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAccount(@PathVariable("name") String name) {
        mailSettingApplicationService.deleteAccount(name);
    }

    @PostMapping(value = ACCOUNT + "/test", produces = MediaType.APPLICATION_JSON_VALUE)
    public MailTestResultDto testAccount(@PathVariable("name") String name) {
        return mailSettingApplicationService.testAccount(name);
    }

    @PutMapping(value = DIRECTORY, consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void saveDirectory(
            @PathVariable("name") @Pattern(regexp = NAME) String name,
            @Valid @RequestBody MailDirectorySettingDataDto data) {
        mailSettingApplicationService.saveDirectory(name, data);
    }

    @DeleteMapping(DIRECTORY)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDirectory(@PathVariable("name") String name) {
        mailSettingApplicationService.deleteDirectory(name);
    }
}
