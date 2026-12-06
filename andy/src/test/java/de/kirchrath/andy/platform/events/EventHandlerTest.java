package de.kirchrath.andy.platform.events;

import de.kirchrath.andy.platform.api.EventHandler;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Method;

import org.junit.jupiter.api.Test;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.kafka.annotation.KafkaListener;

class EventHandlerTest {

    static class Handlers {

        @EventHandler(topics = "andy_task_task", properties = "spring.json.value.default.type=a.B")
        public void withProperties(Object event) {
        }

        @EventHandler(topics = {"one", "two"})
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
    void thatAnEventHandlerWithoutPropertiesShouldResultIntoAListenerWithoutProperties() throws Exception {
        // when
        var listener = AnnotatedElementUtils.findMergedAnnotation(method("withoutProperties"), KafkaListener.class);

        // then
        assertThat(listener).isNotNull();
        assertThat(listener.topics()).containsExactly("one", "two");
        assertThat(listener.properties()).isEmpty();
    }
}
