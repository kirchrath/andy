package de.kirchrath.andy.platform.schedule;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.scheduling.config.ScheduledTaskHolder;
import org.springframework.scheduling.support.ScheduledMethodRunnable;
import org.springframework.test.util.ReflectionTestUtils;

import de.kirchrath.andy.TestcontainersConfig;

/** The schedules are off in the other tests, here they are on. */
@SpringBootTest(properties = {"app.target.sender=true", "app.source.poller=true", "app.document.cleaner=true",
        "app.contract.refresher=true", "app.analysis.planner=true"})
@Import(TestcontainersConfig.class)
class ScheduleIntegrationTest {

    @Autowired
    private ScheduledTaskHolder tasks;

    @Test
    void thatEveryScheduleOfAndyShouldResultIntoACallThroughTheCheckOfTheLead() {
        // when
        var targets = tasks.getScheduledTasks().stream()
                .map(task -> ReflectionTestUtils.getField(task.getTask().getRunnable(), "runnable"))
                .map(runnable -> ((ScheduledMethodRunnable) runnable).getTarget())
                .toList();

        // then
        assertThat(targets).hasSize(5).allMatch(AopUtils::isCglibProxy);
    }
}
