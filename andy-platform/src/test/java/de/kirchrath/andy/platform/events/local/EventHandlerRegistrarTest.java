package de.kirchrath.andy.platform.events.local;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import de.kirchrath.andy.platform.events.EventHandler;
import de.kirchrath.andy.platform.events.TestEvent;

class EventHandlerRegistrarTest {

    static class Handlers {

        @EventHandler(topics = {"${app.kafka.topics.task}", "plain_topic"})
        public void handleTask(TestEvent event) {
        }

        public void notAHandler(TestEvent event) {
        }
    }

    @Test
    void thatABeanWithEventHandlersShouldResultIntoOneSubscriptionPerMethodWithResolvedTopics() {
        // given
        var registrar = new EventHandlerRegistrar(new MockEnvironment().withProperty("app.kafka.topics.task", "andy_task_task"));
        var bean = new Handlers();

        // when
        var returned = registrar.postProcessAfterInitialization(bean, "handlers");

        // then
        assertThat(returned).isSameAs(bean);
        assertThat(registrar.subscriptions()).hasSize(1);
        var subscription = registrar.subscriptions().getFirst();
        assertThat(subscription.consumer()).isEqualTo("handlers#handleTask(TestEvent)");
        assertThat(subscription.topics()).containsExactly("andy_task_task", "plain_topic");
        assertThat(subscription.eventType()).isEqualTo(TestEvent.class);
        assertThat(subscription.bean()).isSameAs(bean);
        assertThat(subscription.method().getName()).isEqualTo("handleTask");
    }

    @Test
    void thatABeanWithoutEventHandlersShouldResultIntoNoSubscription() {
        // given
        var registrar = new EventHandlerRegistrar(new MockEnvironment());

        // when
        registrar.postProcessAfterInitialization(new Object(), "other");

        // then
        assertThat(registrar.subscriptions()).isEmpty();
    }
}
