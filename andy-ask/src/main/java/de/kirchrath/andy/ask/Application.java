package de.kirchrath.andy.ask;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

import de.kirchrath.andy.ask.config.AskProperties;
import de.kirchrath.andy.ask.config.CorsProperties;
import de.kirchrath.andy.ask.config.TopicProperties;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.servers.Server;

@EnableConfigurationProperties({TopicProperties.class, AskProperties.class, CorsProperties.class})
@SpringBootApplication
@OpenAPIDefinition(
        info = @Info(title = "Andy Note API", version = "${spring.application.version}"),
        servers = @Server(url = "/api/andy-ask"))
public class Application {

    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }
}
