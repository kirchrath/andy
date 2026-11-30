package de.kirchrath.andy.graph;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

import de.kirchrath.andy.graph.config.CorsProperties;
import de.kirchrath.andy.graph.config.GraphProperties;
import de.kirchrath.andy.graph.config.TopicProperties;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.servers.Server;

@EnableConfigurationProperties({TopicProperties.class, GraphProperties.class, CorsProperties.class})
@SpringBootApplication
@OpenAPIDefinition(
        info = @Info(title = "Andy Note API", version = "${spring.application.version}"),
        servers = @Server(url = "/api/andy-graph"))
public class Application {

    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }
}
