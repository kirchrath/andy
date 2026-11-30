package de.kirchrath.andy.core.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import de.kirchrath.andy.core.data.entity.LifeArea;
import de.kirchrath.andy.core.outbound.AreaChatClients;
import de.kirchrath.andy.platform.config.AndyMode;
import de.kirchrath.andy.platform.config.AndyProperties;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({AiProperties.class, AiTestProperties.class})
public class AiConfig {

    /** The server edition takes the providers from the configuration; the local edition lets the user choose them. */
    @Bean
    @ConditionalOnProperty(prefix = "andy", name = "mode", havingValue = "server", matchIfMissing = true)
    AiProviders aiProviders(AiProperties aiProperties) {
        return new PropertiesAiProviders(aiProperties);
    }

    /** One chat client per life area; the server edition does not start if an area has no provider (the local edition lets the user choose later). */
    @Bean
    AreaChatClients areaChatClients(
            AiProviders aiProviders, ChatModelFactory chatModelFactory, AndyProperties andyProperties) {
        var clients = new AreaChatClients(aiProviders, chatModelFactory);
        if (andyProperties.mode() == AndyMode.SERVER) {
            for (var area : LifeArea.values()) {
                clients.of(area);
            }
        }
        return clients;
    }
}
