package de.kirchrath.andy.platform.ai;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.simple.JdbcClient;

import de.kirchrath.andy.platform.config.AndyMode;
import de.kirchrath.andy.platform.config.AndyPlatformAutoConfiguration;
import de.kirchrath.andy.platform.config.AndyProperties;
import de.kirchrath.andy.platform.secrets.AndySecretsAutoConfiguration;
import de.kirchrath.andy.platform.secrets.SecretStore;

/**
 * The AI providers and the chat client of each life area, for every service that asks a model (andy-core, andy-ask). Only
 * active where Spring AI is on the class path.
 */
@AutoConfiguration(after = {AndyPlatformAutoConfiguration.class, AndySecretsAutoConfiguration.class})
@ConditionalOnClass(ChatClient.class)
@EnableConfigurationProperties(AiProperties.class)
public class AndyAiAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    ChatModelFactory chatModelFactory() {
        return new ChatModelFactory();
    }

    /** The server edition takes the providers from the configuration. */
    @Bean
    @ConditionalOnMissingBean(AiProviders.class)
    @ConditionalOnProperty(prefix = "andy", name = "mode", havingValue = "server", matchIfMissing = true)
    AiProviders propertiesAiProviders(AiProperties aiProperties) {
        return new PropertiesAiProviders(aiProperties);
    }

    /** The local edition lets the user choose them; the choice is shared by the services in the schema {@code andy_ai}. */
    @Bean
    @ConditionalOnMissingBean(AiProviders.class)
    @ConditionalOnProperty(prefix = "andy", name = "mode", havingValue = "local")
    AiProviders jdbcAiProviders(JdbcClient jdbcClient, SecretStore secretStore) {
        return new JdbcAiProviders(jdbcClient, secretStore);
    }

    /** The server edition does not start if an area has no provider; the local edition lets the user choose later. */
    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean(AiProviders.class)
    AreaChatClients areaChatClients(
            AiProviders aiProviders, ChatModelFactory chatModelFactory, AndyProperties andyProperties) {
        var clients = new AreaChatClients(aiProviders, chatModelFactory);
        if (andyProperties.mode() == AndyMode.SERVER) {
            AiProperties.AREAS.forEach(clients::of);
        }
        return clients;
    }
}
