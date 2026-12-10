package de.kirchrath.andy.contract;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.contract.converter.CancellationDates;
import de.kirchrath.andy.contract.data.entity.NoticeUnit;

class CancellationDatesTest {

    private static final LocalDate START = LocalDate.of(2026, 1, 1);

    @Test
    void thatTheLastDayToGiveNoticeShouldCountBackFromTheEndOfTheFirstTermAndOnFromThereByTheSameDuration() {
        // when / then
        assertThat(CancellationDates.next(START, 12, 3, NoticeUnit.MONTHS, LocalDate.of(2026, 2, 10))).contains(LocalDate.of(2026, 9, 30));
        assertThat(CancellationDates.next(START, 12, 3, NoticeUnit.MONTHS, LocalDate.of(2026, 9, 30))).contains(LocalDate.of(2026, 9, 30));
        assertThat(CancellationDates.next(START, 12, 3, NoticeUnit.MONTHS, LocalDate.of(2026, 10, 1))).contains(LocalDate.of(2027, 9, 30));
        assertThat(CancellationDates.next(START, 1, 14, NoticeUnit.DAYS, LocalDate.of(2026, 3, 1))).contains(LocalDate.of(2026, 3, 17));
        assertThat(CancellationDates.next(START, 24, 4, NoticeUnit.WEEKS, LocalDate.of(2026, 1, 1))).contains(LocalDate.of(2027, 12, 3));
    }

    @Test
    void thatNothingShouldBeComputedWhileAnythingIsMissing() {
        // when / then
        var today = LocalDate.of(2026, 2, 1);
        assertThat(CancellationDates.next(null, 12, 3, NoticeUnit.MONTHS, today)).isEmpty();
        assertThat(CancellationDates.next(START, null, 3, NoticeUnit.MONTHS, today)).isEmpty();
        assertThat(CancellationDates.next(START, 12, null, NoticeUnit.MONTHS, today)).isEmpty();
        assertThat(CancellationDates.next(START, 12, 3, null, today)).isEmpty();
    }
}
