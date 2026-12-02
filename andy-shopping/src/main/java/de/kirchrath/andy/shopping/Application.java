package de.kirchrath.andy.shopping;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

import de.kirchrath.andy.shopping.config.TopicProperties;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.servers.Server;

@EnableConfigurationProperties(TopicProperties.class)
@SpringBootApplication
@OpenAPIDefinition(
        info = @Info(title = "Andy ShoppingItem API", version = "${spring.application.version}"),
        servers = @Server(url = "/api/andy-shopping"))
public class Application {

    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }
}
