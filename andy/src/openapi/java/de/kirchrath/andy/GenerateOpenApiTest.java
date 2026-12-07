package de.kirchrath.andy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.LinkedHashMap;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import de.kirchrath.andy.appointment.api.AppointmentEventDto;
import de.kirchrath.andy.appointment.config.AppointmentTopicProperties;
import de.kirchrath.andy.note.api.NoteEventDto;
import de.kirchrath.andy.note.config.NoteTopicProperties;
import de.kirchrath.andy.project.api.ProjectEventDto;
import de.kirchrath.andy.project.config.ProjectTopicProperties;
import de.kirchrath.andy.task.api.TaskEventDto;
import de.kirchrath.andy.task.config.TaskTopicProperties;
import de.kirchrath.andy.tenant.api.TenantStatusEventDto;
import de.kirchrath.andy.tenant.config.TenantTopicProperties;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.core.util.Yaml31;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.SpecVersion;
import io.swagger.v3.oas.models.info.Info;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class GenerateOpenApiTest {

    /** The services that consume events of andy and generate their DTOs from a copy of kafka-api.yaml. */
    private static final List<Path> KAFKA_API_COPIES = List.of(
            Path.of("../andy-admin/src/main/resources/kafka-api/andy.yaml"));

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TenantTopicProperties tenantTopics;

    @Autowired
    private TaskTopicProperties taskTopics;

    @Autowired
    private AppointmentTopicProperties appointmentTopics;

    @Autowired
    private NoteTopicProperties noteTopics;

    @Autowired
    private ProjectTopicProperties projectTopics;

    @Value("${spring.application.version}")
    private String version;

    @Test
    void thatGeneratingTheApiDocsShouldResultIntoAnOpenApiFile() throws Exception {
        // given
        var openApiFile = Path.of("openapi.yaml");

        // when
        var apiDocs = mockMvc.perform(get("/v3/api-docs.yaml"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        Files.writeString(openApiFile, apiDocs);

        // then
        assertThat(openApiFile).hasContent(apiDocs);
    }

    @Test
    void thatGeneratingTheKafkaApiDocsShouldResultIntoAKafkaApiFileAndItsCopies() throws Exception {
        // given
        var kafkaApiFile = Path.of("kafka-api.yaml");
        // A fixed order keeps the generated files stable.
        var events = new LinkedHashMap<Class<?>, String>();
        events.put(TenantStatusEventDto.class, "Published on topic " + tenantTopics.tenantStatus()
                + ". The key of each message is the id of the tenant.");
        events.put(TaskEventDto.class, "Published on topic " + taskTopics.task()
                + ". The key of each message is the id of the task.");
        events.put(AppointmentEventDto.class, "Published on topic " + appointmentTopics.appointment()
                + ". The key of each message is the id of the appointment.");
        events.put(NoteEventDto.class, "Published on topic " + noteTopics.note()
                + ". The key of each message is the id of the note.");
        events.put(ProjectEventDto.class, "Published on topic " + projectTopics.project()
                + ". The key of each message is the id of the project.");
        var kafkaApi = new OpenAPI(SpecVersion.V31)
                .openapi("3.1.0")
                .info(new Info()
                        .title("Andy Kafka API")
                        .version(version)
                        .description("Events published by andy on Kafka for other services. The key of each message is "
                                + "the id of the event."))
                .components(new Components());

        // when
        events.forEach((event, description) -> {
            ModelConverters.getInstance(true).readAll(event).forEach(kafkaApi.getComponents()::addSchemas);
            kafkaApi.getComponents().getSchemas().get(event.getSimpleName()).description(description);
        });
        var content = Yaml31.pretty(kafkaApi);
        Files.writeString(kafkaApiFile, content);
        for (var copy : KAFKA_API_COPIES) {
            Files.createDirectories(copy.getParent());
            Files.writeString(copy, content);
        }

        // then
        assertThat(kafkaApiFile).content().contains("TenantStatusEventDto", "TenantStatusDto", "TaskEventDto", "AppointmentEventDto", "NoteEventDto", "ProjectEventDto", "AuditDto",
                "Published on topic " + tenantTopics.tenantStatus(), "Published on topic " + taskTopics.task());
        KAFKA_API_COPIES.forEach(copy -> assertThat(copy).hasContent(content));
    }
}
