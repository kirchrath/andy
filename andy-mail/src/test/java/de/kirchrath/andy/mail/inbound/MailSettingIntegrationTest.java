package de.kirchrath.andy.mail.inbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.GenericContainer;

import de.kirchrath.andy.mail.config.GreenMailConfig;
import de.kirchrath.andy.mail.config.TestcontainersConfig;
import de.kirchrath.andy.mail.data.repository.MailAccountSettingRepository;
import de.kirchrath.andy.mail.data.repository.MailDirectorySettingRepository;
import de.kirchrath.andy.mail.services.MailApplicationService;
import de.kirchrath.andy.platform.secrets.SecretStore;

@SpringBootTest(properties = {
    "andy.mode=local",
    "andy.security.local-token=t0k",
    "spring.autoconfigure.exclude=org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration",
    "app.mail.poll-interval=1h"
})
@AutoConfigureMockMvc
@Import({TestcontainersConfig.class, GreenMailConfig.class})
class MailSettingIntegrationTest {

    private static final String BEARER = "Bearer t0k";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MailAccountSettingRepository accountRepository;

    @Autowired
    private MailDirectorySettingRepository directoryRepository;

    @Autowired
    private MailApplicationService mailApplicationService;

    @Autowired
    private SecretStore secretStore;

    @Autowired
    private GenericContainer<?> greenMailContainer;

    @BeforeEach
    void clean() {
        accountRepository.deleteAll();
        directoryRepository.deleteAll();
        secretStore.remove("mail.work");
    }

    private String account(String username) {
        return "{\"username\":\"" + username + "\",\"host\":\"" + greenMailContainer.getHost() + "\",\"port\":"
                + greenMailContainer.getMappedPort(GreenMailConfig.IMAPS_PORT) + ",\"folder\":\"INBOX\",\"area\":\"WORK\"}";
    }

    @Test
    void thatWithoutTokenTheAnswerShouldBe401() throws Exception {
        mockMvc.perform(get("/settings/mail")).andExpect(status().isUnauthorized());
    }

    @Test
    void thatAnAccountAndADirectoryShouldBeSetUpListedPolledByNameAndDeleted() throws Exception {
        // when
        mockMvc.perform(put("/settings/mail/accounts/work").header("Authorization", BEARER)
                        .contentType(MediaType.APPLICATION_JSON).content(account(GreenMailConfig.TEST_ADDRESS)))
                .andExpect(status().isNoContent());
        mockMvc.perform(put("/settings/mail/directories/outlook").header("Authorization", BEARER)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"path\":\"/tmp\",\"area\":\"PERSONAL\"}"))
                .andExpect(status().isNoContent());

        // then
        mockMvc.perform(get("/settings/mail").header("Authorization", BEARER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accounts[0].name").value("work"))
                .andExpect(jsonPath("$.accounts[0].passwordSet").value(false))
                .andExpect(jsonPath("$.accounts[0].data.area").value("WORK"))
                .andExpect(jsonPath("$.directories[0].name").value("outlook"));
        assertThat(mailApplicationService.findAccountNames()).containsExactly("work");
        assertThat(mailApplicationService.findDirectoryNames()).containsExactly("outlook");
        mockMvc.perform(delete("/settings/mail/accounts/work").header("Authorization", BEARER))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/settings/mail/directories/outlook").header("Authorization", BEARER))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/settings/mail/accounts/work").header("Authorization", BEARER))
                .andExpect(status().isNotFound());
    }

    @Test
    void thatTheTestShouldBeGoodWithTheRightPasswordAndBadWithoutOrWithAWrongOne() throws Exception {
        // given
        mockMvc.perform(put("/settings/mail/accounts/work").header("Authorization", BEARER)
                        .contentType(MediaType.APPLICATION_JSON).content(account(GreenMailConfig.TEST_ADDRESS)))
                .andExpect(status().isNoContent());

        // when / then
        mockMvc.perform(post("/settings/mail/accounts/work/test").header("Authorization", BEARER))
                .andExpect(jsonPath("$.ok").value(false));
        secretStore.put("mail.work", "wrong");
        mockMvc.perform(post("/settings/mail/accounts/work/test").header("Authorization", BEARER))
                .andExpect(jsonPath("$.ok").value(false));
        secretStore.put("mail.work", GreenMailConfig.PASSWORD);
        mockMvc.perform(post("/settings/mail/accounts/work/test").header("Authorization", BEARER))
                .andExpect(jsonPath("$.ok").value(true));
    }

    @Test
    void thatAnAccountAndADirectoryMustNotShareANameAndNamesAndPortsMustBeValid() throws Exception {
        // given
        mockMvc.perform(put("/settings/mail/directories/same").header("Authorization", BEARER)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"path\":\"/tmp\",\"area\":\"WORK\"}"))
                .andExpect(status().isNoContent());

        // when / then
        mockMvc.perform(put("/settings/mail/accounts/same").header("Authorization", BEARER)
                        .contentType(MediaType.APPLICATION_JSON).content(account("a@b")))
                .andExpect(status().isConflict());
        mockMvc.perform(put("/settings/mail/accounts/bad name").header("Authorization", BEARER)
                        .contentType(MediaType.APPLICATION_JSON).content(account("a@b")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/settings/mail/accounts/ok").header("Authorization", BEARER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"a\",\"host\":\"h\",\"port\":0,\"folder\":\"f\",\"area\":\"WORK\"}"))
                .andExpect(status().isBadRequest());
    }
}
