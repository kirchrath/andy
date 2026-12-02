package de.kirchrath.andy.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import de.kirchrath.andy.core.config.ChatModelTestConfig;
import de.kirchrath.andy.core.config.TestcontainersConfig;
import de.kirchrath.andy.core.config.TopicProperties;
import de.kirchrath.andy.core.dto.AlertEventDto;
import de.kirchrath.andy.core.dto.AppointmentEventDto;
import de.kirchrath.andy.core.dto.ContractEventDto;
import de.kirchrath.andy.core.dto.ElementEventDto;
import de.kirchrath.andy.core.dto.InvoiceEventDto;
import de.kirchrath.andy.core.dto.NoteEventDto;
import de.kirchrath.andy.core.dto.ProjectProposalEventDto;
import de.kirchrath.andy.core.dto.TaskEventDto;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.core.util.Yaml31;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.SpecVersion;
import io.swagger.v3.oas.models.info.Info;

@SpringBootTest(properties = {
        // The local edition has the settings endpoints too, so that the user interface gets their types.
        "andy.mode=local",
        "andy.security.local-token=openapi",
        "spring.autoconfigure.exclude=org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration",
        "app.classification.interval=1h",
        // A provider exported in the shell (e.g. SPRING_AI_MODEL_CHAT for the stack) must not replace the mock.
        "spring.ai.model.chat=none"})
@AutoConfigureMockMvc
@Import({TestcontainersConfig.class, ChatModelTestConfig.class})
class GenerateOpenApiTest {

    /** Services that consume events of andy-core and generate their Java types from a copy of kafka-api.yaml. */
    private static final List<Path> KAFKA_API_CONSUMER_COPIES =
            List.of(
                    Path.of("../andy-task/src/main/resources/kafka-api/andy-core.yaml"),
                    Path.of("../andy-alert/src/main/resources/kafka-api/andy-core.yaml"),
                    Path.of("../andy-note/src/main/resources/kafka-api/andy-core.yaml"),
                    Path.of("../andy-appointment/src/main/resources/kafka-api/andy-core.yaml"),
                    Path.of("../andy-project/src/main/resources/kafka-api/andy-core.yaml"),
                    Path.of("../andy-invoice/src/main/resources/kafka-api/andy-core.yaml"),
                    Path.of("../andy-contract/src/main/resources/kafka-api/andy-core.yaml"),
                    Path.of("../andy-shopping/src/main/resources/kafka-api/andy-core.yaml"));

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TopicProperties topicProperties;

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
    void thatGeneratingTheKafkaApiDocsShouldResultIntoAKafkaApiFile() throws Exception {
        // given
        var kafkaApiFile = Path.of("kafka-api.yaml");
        var topics = new LinkedHashMap<Class<?>, String>();
        topics.put(TaskEventDto.class, topicProperties.task());
        topics.put(AlertEventDto.class, topicProperties.alert());
        topics.put(AppointmentEventDto.class, topicProperties.appointment());
        topics.put(InvoiceEventDto.class, topicProperties.invoice());
        topics.put(ContractEventDto.class, topicProperties.contract());
        topics.put(NoteEventDto.class, topicProperties.note());
        topics.put(ProjectProposalEventDto.class, topicProperties.projectProposal());
        var kafkaApi = new OpenAPI(SpecVersion.V31)
                .openapi("3.1.0")
                .info(new Info()
                        .title("Andy Core Kafka API")
                        .version(version)
                        .description("Events published by andy-core on Kafka. The key of each message is the id of the event."))
                .components(new Components());

        // when
        ModelConverters.getInstance(true).readAll(ElementEventDto.class).forEach(kafkaApi.getComponents()::addSchemas);
        topics.forEach((type, topic) -> {
            ModelConverters.getInstance(true).readAll(type).forEach(kafkaApi.getComponents()::addSchemas);
            kafkaApi.getComponents().getSchemas().get(type.getSimpleName())
                    .description("Published on topic " + topic + ". The key of each message is the id of the event.");
        });
        var kafkaApiContent = Yaml31.pretty(kafkaApi);
        Files.writeString(kafkaApiFile, kafkaApiContent);
        for (var copy : KAFKA_API_CONSUMER_COPIES) {
            Files.createDirectories(copy.getParent());
            Files.writeString(copy, kafkaApiContent);
        }

        // then
        assertThat(kafkaApiFile).content()
                .contains("ElementEventDto", "discriminator", "TaskEventDto", "NoteEventDto", "Published on topic " + topicProperties.task());
        assertThat(KAFKA_API_CONSUMER_COPIES).allSatisfy(copy -> assertThat(copy).hasContent(kafkaApiContent));
    }
}
