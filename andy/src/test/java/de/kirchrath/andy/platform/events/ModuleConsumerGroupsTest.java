package de.kirchrath.andy.platform.events;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.platform.api.EventHandler;

class ModuleConsumerGroupsTest {

    public static class Handler {

        @EventHandler(topics = "andy_task_task", retryTopic = "andy_platform_task_retry")
        public void handle(TestEvent event) {
        }
    }

    private final ModuleConsumerGroups groups = new ModuleConsumerGroups("de.kirchrath.andy");

    @Test
    void thatAHandlerOfAModuleShouldResultIntoTheConsumerGroupOfThatModule() throws Exception {
        // given
        var method = Handler.class.getMethod("handle", TestEvent.class);

        // when
        var attributes = groups.apply(Map.of("groupId", "", "topics", new String[] {"andy_task_task"}), method);

        // then
        assertThat(attributes).containsEntry("groupId", "andy-platform").containsKey("topics");
    }

    @Test
    void thatAHandlerWithAnOwnGroupShouldResultIntoItsGroup() throws Exception {
        // given
        var method = Handler.class.getMethod("handle", TestEvent.class);
        var attributes = Map.<String, Object>of("groupId", "own");

        // when / then
        assertThat(groups.apply(attributes, method)).isSameAs(attributes);
    }

    @Test
    void thatAHandlerOutsideTheModulesOrNoMethodShouldResultIntoTheAttributesUnchanged() throws Exception {
        // given
        var outside = Object.class.getMethod("toString");
        var attributes = Map.<String, Object>of("groupId", "");

        // when / then
        assertThat(groups.apply(attributes, outside)).isSameAs(attributes);
        assertThat(groups.apply(attributes, Handler.class)).isSameAs(attributes);
        assertThat(new ModuleConsumerGroups("de.kirchrath.andy.platform.events").apply(
                attributes, Handler.class.getMethod("handle", TestEvent.class))).isSameAs(attributes);
    }
}
