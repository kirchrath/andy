package de.kirchrath.andy.platform.events;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.kafka.support.KafkaHeaders;

@ExtendWith(OutputCaptureExtension.class)
class DeadLetterReaderTest {

    private final DeadLetterReader reader = new DeadLetterReader("andy-tenant");

    @Test
    void thatADeadLetterShouldResultIntoOneLogLineWithItsTopicTenantAndError(CapturedOutput output) {
        // given
        var record = new ConsumerRecord<byte[], byte[]>("andy_andy_dlt", 0, 0, new byte[0], new byte[0]);
        record.headers().add(KafkaHeaders.DLT_ORIGINAL_TOPIC, bytes("andy_task_task"));
        record.headers().add("andy-tenant", bytes("0f8fad5b-d9cb-469f-a165-70867728950e"));
        record.headers().add(KafkaHeaders.DLT_EXCEPTION_MESSAGE, bytes("boom"));

        // when
        reader.read(record);

        // then
        assertThat(output).contains(
                "Dead letter from andy_task_task for tenant 0f8fad5b-d9cb-469f-a165-70867728950e: boom");
    }

    @Test
    void thatADeadLetterWithoutHeadersShouldResultIntoPlaceholders(CapturedOutput output) {
        // when
        reader.read(new ConsumerRecord<>("andy_andy_dlt", 0, 0, new byte[0], new byte[0]));

        // then
        assertThat(output).contains("Dead letter from - for tenant -: -");
    }

    private byte[] bytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }
}
