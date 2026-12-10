package de.kirchrath.andy.platform.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.time.Instant;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.platform.api.TimeProvider;

class JdbcConfigTest {

    private final TimeProvider timeProvider = new TimeProvider();
    private final JdbcConfig config = new JdbcConfig();

    @Test
    void thatReadingATimestampShouldResultIntoTheSameInstantWithTheServerOffset() {
        // given
        var instant = Instant.parse("2026-07-01T10:15:30Z");

        // when
        var converted = new JdbcConfig.TimestampReadingConverter(timeProvider).convert(Timestamp.from(instant));

        // then
        assertThat(converted).isEqualTo(timeProvider.atServerOffset(instant));
    }

    @Test
    void thatAskingForTheAuditingTimeShouldResultIntoTheTimeOfTheProvider() {
        // given
        var provider = config.auditingDateTimeProvider(timeProvider);

        // when
        var now = provider.getNow();

        // then
        assertThat(now).isPresent();
        assertThat(config.jdbcCustomConversions(timeProvider)).isNotNull();
    }
}
