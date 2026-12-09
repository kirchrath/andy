package de.kirchrath.andy.webpush;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;

class WebPushServerEditionTest {

    @Configuration
    @ComponentScan("de.kirchrath.andy.webpush")
    static class ScanConfig {
    }

    @Test
    void thatTheLocalEditionShouldStartWithoutAnyWebPushBean() {
        // given / when / then
        new ApplicationContextRunner().withUserConfiguration(ScanConfig.class).withPropertyValues("andy.mode=local").run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBeansOfType(Object.class).values()).noneMatch(bean -> bean.getClass().getName().startsWith("de.kirchrath.andy.webpush.") && !(bean instanceof ScanConfig));
        });
    }
}
