package de.kirchrath.andy.platform.security;

import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.context.annotation.Bean;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Test configuration only: excluded from the component scan of andy, which would otherwise apply its exclusions. */
@SpringBootConfiguration
@TestComponent
@EnableAutoConfiguration(excludeName = {
        "org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration",
        "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration",
        "de.kirchrath.andy.platform.events.EventBusAutoConfiguration",
        "de.kirchrath.andy.platform.events.local.LocalEventBusAutoConfiguration"})
public class SecurityTestApplication {

    @Bean
    JwtDecoder jwtDecoder() {
        return token -> {
            throw new BadJwtException("rejected: " + token);
        };
    }

    @TestComponent
    @RestController
    static class Endpoints {

        @GetMapping("/things")
        String things() {
            return "things";
        }

        @GetMapping("/actuator/health")
        String health() {
            return "UP";
        }

        @GetMapping("/ws")
        String webSocket() {
            return "ws";
        }
    }
}
