package de.kirchrath.andy.platform.schedule;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import javax.sql.DataSource;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.scheduling.annotation.Scheduled;
import org.testcontainers.postgresql.PostgreSQLContainer;

import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.tenancy.TenantSchemaDataSource;

/** Two instances of andy at one database. */
class LeadershipIntegrationTest {

    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7");

    /** A schedule like the ones of the modules. */
    static class Schedule {

        private final AtomicInteger runs = new AtomicInteger();

        @Scheduled(fixedDelay = 1000)
        public void run() {
            runs.incrementAndGet();
        }

        public int runs() {
            return runs.get();
        }
    }

    private final Leadership first = instance();
    private final Leadership second = instance();

    @BeforeAll
    static void start() {
        POSTGRES.start();
    }

    @AfterAll
    static void stop() {
        POSTGRES.stop();
    }

    @AfterEach
    void release() throws SQLException {
        first.close();
        second.close();
    }

    @Test
    void thatTwoInstancesShouldResultIntoOneLeadingUntilItStops() throws SQLException {
        // when / then
        assertThat(first.isHeld()).isTrue();
        assertThat(second.isHeld()).isFalse();
        assertThat(first.isHeld()).isTrue();

        // when
        first.close();

        // then
        assertThat(second.isHeld()).isTrue();
        assertThat(first.isHeld()).isFalse();
    }

    @Test
    void thatALostConnectionShouldResultIntoTheLeadForTheOtherInstance() throws Exception {
        // given
        first.isHeld();
        POSTGRES.execInContainer("psql", "-U", POSTGRES.getUsername(), "-c",
                "SELECT pg_terminate_backend(pid) FROM pg_locks WHERE locktype = 'advisory'");

        // when / then
        assertThat(second.isHeld()).isTrue();
        assertThat(first.isHeld()).isFalse();
    }

    @Test
    void thatNoDatabaseShouldResultIntoNoLead() {
        // given
        var context = new TenantContext("public");
        var unreachable = new Leadership(new DriverManagerDataSource("jdbc:postgresql://localhost:1/andy"), context);

        // when / then
        assertThat(unreachable.isHeld()).isFalse();
    }

    @Test
    void thatALockThatCannotBeTakenShouldResultIntoNoLeadAndAClosedConnection() throws SQLException {
        // given
        var connection = mock(Connection.class);
        var dataSource = mock(DataSource.class);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.createStatement()).thenThrow(new SQLException("The database restarts"));

        // when / then
        assertThat(new Leadership(dataSource, new TenantContext("public")).isHeld()).isFalse();
        verify(connection).close();
    }

    @Test
    void thatAConnectionThatDoesNotAnswerShouldResultIntoItsEndAndANewLead() throws SQLException {
        // given
        var silent = mock(Connection.class);
        var fresh = mock(Connection.class);
        var dataSource = mock(DataSource.class);
        when(dataSource.getConnection()).thenReturn(silent, fresh);
        for (var connection : List.of(silent, fresh)) {
            var statement = mock(Statement.class);
            var result = mock(ResultSet.class);
            when(connection.createStatement()).thenReturn(statement);
            when(statement.executeQuery(anyString())).thenReturn(result);
            when(result.getBoolean(1)).thenReturn(true);
        }
        doThrow(new SQLException("Closed already")).when(silent).close();
        var leadership = new Leadership(dataSource, new TenantContext("public"));
        leadership.isHeld();

        // when
        var held = leadership.isHeld();

        // then
        assertThat(held).isTrue();
        verify(silent).abort(any());
        verify(fresh, never()).close();
    }

    @Test
    void thatTheSchedulesOfTwoInstancesShouldResultIntoRunsInTheLeadingOneOnly() {
        // given
        var leading = scheduleOf(first);
        var waiting = scheduleOf(second);

        // when
        leading.run();
        waiting.run();
        leading.run();

        // then
        assertThat(leading.runs()).isEqualTo(2);
        assertThat(waiting.runs()).isZero();
    }

    @Test
    void thatABeanWithoutScheduleShouldResultIntoTheSameBean() {
        // given
        var bean = new Object();

        // when / then
        assertThat(processor(first).postProcessAfterInitialization(bean, "bean")).isSameAs(bean);
    }

    private static Schedule scheduleOf(Leadership leadership) {
        return (Schedule) processor(leadership).postProcessAfterInitialization(new Schedule(), "schedule");
    }

    private static LeaderSchedulePostProcessor processor(Leadership leadership) {
        var beans = new StaticListableBeanFactory();
        beans.addBean("leadership", leadership);
        return new LeaderSchedulePostProcessor(beans.getBeanProvider(Leadership.class));
    }

    private static Leadership instance() {
        var context = new TenantContext("public");
        POSTGRES.start();
        var dataSource = new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        return new Leadership(new TenantSchemaDataSource(dataSource, context), context);
    }
}
