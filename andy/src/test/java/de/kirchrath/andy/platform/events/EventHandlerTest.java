package de.kirchrath.andy.platform.events;

import de.kirchrath.andy.platform.api.EventHandler;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Method;

import org.junit.jupiter.api.Test;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.kafka.retrytopic.SameIntervalTopicReuseStrategy;

class EventHandlerTest {

    static class Handlers {

        @EventHandler(topics = "andy_task_task", retryTopic = "andy_graph_task_retry", properties = "spring.json.value.default.type=a.B")
        public void withProperties(Object event) {
        }

        @EventHandler(topics = {"one", "two"}, retryTopic = "andy_graph_one_retry")
        public void withoutProperties(Object event) {
        }
    }

    private Method method(String name) throws NoSuchMethodException {
        return Handlers.class.getMethod(name, Object.class);
    }

    @Test
    void thatAnEventHandlerShouldResultIntoAKafkaListenerWithItsTopicsAndProperties() throws Exception {
        // when
        var listener = AnnotatedElementUtils.findMergedAnnotation(method("withProperties"), KafkaListener.class);

        // then
        assertThat(listener).isNotNull();
        assertThat(listener.topics()).containsExactly("andy_task_task");
        assertThat(listener.properties()).containsExactly("spring.json.value.default.type=a.B");
    }

    @Test
    void thatAnEventHandlerShouldResultIntoARetryTopicOfItsOwnAndTheDeadLetterTopicOfTheService() throws Exception {
        // when
        var retry = AnnotatedElementUtils.findMergedAnnotation(method("withProperties"), RetryableTopic.class);

        // then
        assertThat(retry).isNotNull();
        assertThat(retry.retryTopicSuffix()).isEqualTo("andy_graph_task_retry");
        assertThat(retry.dltTopicSuffix()).isEqualTo("${app.kafka.topics.dlt}");
        assertThat(retry.attempts()).isEqualTo("#{${andy.events.retries:10} + 1}");
        assertThat(retry.sameIntervalTopicReuseStrategy()).isEqualTo(SameIntervalTopicReuseStrategy.SINGLE_TOPIC);
    }

    @Test
    void thatAnEventHandlerWithoutPropertiesShouldResultIntoAListenerWithoutProperties() throws Exception {
        // when
        var listener = AnnotatedElementUtils.findMergedAnnotation(method("withoutProperties"), KafkaListener.class);

        // then
        assertThat(listener).isNotNull();
        assertThat(listener.topics()).containsExactly("one", "two");
        assertThat(listener.properties()).isEmpty();
    }
}
