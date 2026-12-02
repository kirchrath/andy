package de.kirchrath.andy.ask.config;

import java.util.Map;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

import de.kirchrath.andy.ask.ScriptedChatModel;
import de.kirchrath.andy.platform.ai.AreaChatClients;

/** Answers every question of both life areas as the test scripts the one chat model. */
@TestConfiguration(proxyBeanMethods = false)
public class AskTestConfig {

    @Bean
    ScriptedChatModel scriptedChatModel() {
        return new ScriptedChatModel();
    }

    @Bean
    AreaChatClients areaChatClients(ScriptedChatModel model) {
        var client = ChatClient.builder(model).build();
        return new AreaChatClients(Map.of("PERSONAL", client, "WORK", client));
    }
}
