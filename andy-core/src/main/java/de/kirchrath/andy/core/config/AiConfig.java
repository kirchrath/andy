package de.kirchrath.andy.core.config;

import java.util.EnumMap;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import de.kirchrath.andy.core.data.entity.LifeArea;
import de.kirchrath.andy.core.outbound.AreaChatClients;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AiProperties.class)
public class AiConfig {

    /** The server edition takes the providers from the configuration; another edition defines its own bean. */
    @Bean
    @ConditionalOnMissingBean(AiProviders.class)
    AiProviders aiProviders(AiProperties aiProperties) {
        return new PropertiesAiProviders(aiProperties);
    }

    /** One chat client per life area; andy-core does not start if an area has no or an unknown provider. */
    @Bean
    AreaChatClients areaChatClients(AiProviders aiProviders, ChatModelFactory chatModelFactory) {
        var clients = new EnumMap<LifeArea, ChatClient>(LifeArea.class);
        for (var area : LifeArea.values()) {
            clients.put(area, ChatClient.builder(chatModelFactory.create(aiProviders.providerFor(area))).build());
        }
        return new AreaChatClients(clients);
    }
}
