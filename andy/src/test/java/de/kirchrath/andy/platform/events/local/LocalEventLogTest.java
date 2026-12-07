package de.kirchrath.andy.platform.events.local;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Method;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import de.kirchrath.andy.platform.api.CurrentUser;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.events.EventTenant;
import de.kirchrath.andy.platform.events.TestEvent;
import tools.jackson.databind.json.JsonMapper;

/** The log with a real database: what the handlers rely on after a restart. */
@Testcontainers
class LocalEventLogTest {

    private static final UUID TENANT = UUID.randomUUID();

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(DockerImageName.parse("postgres:18.7"));

    static class Probe {

        final List<String> handled = new ArrayList<>();
        boolean fail;

        public void handle(TestEvent event) {
            if (fail) {
                throw new IllegalStateException("broken");
            }
            handled.add(event.name());
        }
    }

    private LocalEventLog log;
    private JdbcClient jdbc;

    @BeforeEach
    void setUp() {
        var dataSource = new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        jdbc = JdbcClient.create(dataSource);
        log = new LocalEventLog(jdbc, new DataSourceTransactionManager(dataSource), new TenantContext("andy"));
        log.createTables();
        jdbc.sql("TRUNCATE andy_events.event_log, andy_events.event_offset, andy_events.event_dead_letter").update();
    }

    private LocalEventConsumer consumer(String name, Probe probe, int retries) throws NoSuchMethodException {
        Method method = Probe.class.getMethod("handle", TestEvent.class);
        var subscription = new LocalSubscription(name, List.of("topic_a", "topic_b"), probe, method, TestEvent.class);
        var properties = new LocalEventBusProperties(retries, Duration.ofMillis(1), Duration.ofSeconds(1));
        return new LocalEventConsumer(log, JsonMapper.builder().build(), subscription, properties, d -> { }, new EventTenant(),
                new CurrentUser());
    }

    @Test
    void thatCreatingTheTablesTwiceShouldResultIntoNoError() {
        // when / then
        log.createTables();
        log.createTables();
        assertThat(log.deadLetterCount()).isZero();
    }

    @Test
    void thatAppendedEventsShouldResultIntoPositionsInTheOrderOfPublishingAndOnlyThoseOfTheTopics() {
        // given
        var key = UUID.randomUUID();
        var first = log.append("topic_a", key, TENANT, "owner-sub", "{\"name\":\"1\"}");
        log.append("other_topic", key, TENANT, null, "{\"name\":\"x\"}");
        var third = log.append("topic_b", key, null, null, "{\"name\":\"3\"}");

        // when
        var all = log.next(List.of("topic_a", "topic_b"), 0, 10);
        var afterFirst = log.next(List.of("topic_a", "topic_b"), first, 10);
        var limited = log.next(List.of("topic_a", "topic_b"), 0, 1);

        // then
        assertThat(third).isGreaterThan(first);
        assertThat(all).extracting(LoggedEvent::payload).containsExactly("{\"name\":\"1\"}", "{\"name\":\"3\"}");
        assertThat(all).extracting(LoggedEvent::key).containsOnly(key);
        assertThat(all).extracting(LoggedEvent::topic).containsExactly("topic_a", "topic_b");
        assertThat(all).extracting(LoggedEvent::tenantId).containsExactly(TENANT, null);
        assertThat(all).extracting(LoggedEvent::userId).containsExactly("owner-sub", null);
        assertThat(afterFirst).extracting(LoggedEvent::id).containsExactly(third);
        assertThat(limited).hasSize(1);
    }

    @Test
    void thatTheOffsetShouldBeZeroForANewHandlerAndKeepTheLastValueWhenSavedAgain() {
        // then
        assertThat(log.offset("new")).isZero();

        // when
        log.saveOffset("handler", 5);
        log.saveOffset("handler", 9);

        // then
        assertThat(log.offset("handler")).isEqualTo(9);
        assertThat(log.offset("other")).isZero();
    }

    @Test
    void thatADeadLetterShouldBeKeptAndALongErrorBeCut() {
        // given
        var event = new LoggedEvent(7, "topic_a", UUID.randomUUID(), TENANT, null, "{\"name\":\"bad\"}");

        // when
        log.deadLetter("handler", event, "short");
        log.deadLetter("handler", event, "x".repeat(5000));

        // then
        assertThat(log.deadLetterCount()).isEqualTo(2);
        var lengths = jdbc.sql("SELECT length(error) FROM andy_events.event_dead_letter ORDER BY id").query(Integer.class).list();
        assertThat(lengths).containsExactly(5, 2000);
    }

    @Test
    void thatAHandlerAfterARestartShouldContinueAfterTheLastHandledEventAndANewHandlerReadTheWholeHistory() throws Exception {
        // given
        var key = UUID.randomUUID();
        log.append("topic_a", key, TENANT, null, "{\"name\":\"one\"}");
        log.append("topic_b", key, null, null, "{\"name\":\"two\"}");
        var before = new Probe();
        consumer("handler", before, 0).poll();

        // when: the application restarts, one more event came, and a second handler is new
        log.append("topic_a", key, TENANT, null, "{\"name\":\"three\"}");
        var after = new Probe();
        consumer("handler", after, 0).poll();
        var newcomer = new Probe();
        consumer("newcomer", newcomer, 0).poll();

        // then
        assertThat(before.handled).containsExactly("one", "two");
        assertThat(after.handled).containsExactly("three");
        assertThat(newcomer.handled).containsExactly("one", "two", "three");
    }

    @Test
    void thatAnEventThatFailsShouldResultIntoADeadLetterInTheDatabaseAndTheHandlerGoingOn() throws Exception {
        // given
        var key = UUID.randomUUID();
        log.append("topic_a", key, TENANT, null, "{\"name\":\"bad\"}");
        var probe = new Probe();
        probe.fail = true;
        consumer("handler", probe, 1).poll();
        probe.fail = false;
        log.append("topic_a", key, TENANT, null, "{\"name\":\"good\"}");

        // when
        consumer("handler", probe, 1).poll();

        // then
        assertThat(log.deadLetterCount()).isEqualTo(1);
        assertThat(probe.handled).containsExactly("good");
        assertThat(log.offset("handler")).isEqualTo(
                log.next(List.of("topic_a"), 0, 10).getLast().id());
    }
}
