package de.kirchrath.andy.admin;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

import de.kirchrath.andy.admin.config.TenantProperties;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.servers.Server;

@EnableConfigurationProperties(TenantProperties.class)
@SpringBootApplication
@OpenAPIDefinition(
        info = @Info(title = "Andy Admin API", version = "${spring.application.version}"),
        servers = @Server(url = "/api/andy-admin"))
public class Application {

    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }
}
