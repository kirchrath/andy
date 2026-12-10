package de.kirchrath.andy.contract.converter;

import java.time.LocalDate;
import java.util.Optional;

import de.kirchrath.andy.contract.data.entity.NoticeUnit;

/**
 * The last day to give notice. A term runs from the start for the duration and then renews itself for the same duration; it ends
 * on the day before the next start, and the notice period counts back from that last day.
 */
public final class CancellationDates {

    private CancellationDates() {
    }

    /** The first last day to give notice that is not before {@code today}; empty if start, duration or notice period is unknown. */
    public static Optional<LocalDate> next(LocalDate start, Integer durationMonths, Integer noticeAmount, NoticeUnit noticeUnit,
            LocalDate today) {
        if (start == null || durationMonths == null || noticeAmount == null || noticeUnit == null) {
            return Optional.empty();
        }
        var term = 1;
        while (true) {
            var lastDay = start.plusMonths((long) term * durationMonths).minusDays(1);
            var deadline = switch (noticeUnit) {
                case DAYS -> lastDay.minusDays(noticeAmount);
                case WEEKS -> lastDay.minusWeeks(noticeAmount);
                case MONTHS -> lastDay.minusMonths(noticeAmount);
            };
            if (!deadline.isBefore(today)) {
                return Optional.of(deadline);
            }
            term++;
        }
    }
}
