package ke.uwezo.backend.overview;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;

public record PeriodWindow(Period period, Instant start, Instant end, List<LocalDate> days) {

	public static PeriodWindow of(Period period, Clock clock) {
		LocalDate today = LocalDate.now(clock.withZone(ZoneOffset.UTC));
		LocalDate startDate = switch (period) {
			case DAY -> today;
			case WEEK -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
			case MONTH -> today.withDayOfMonth(1);
		};
		LocalDate endDate = switch (period) {
			case DAY -> startDate.plusDays(1);
			case WEEK -> startDate.plusWeeks(1);
			case MONTH -> startDate.plusMonths(1);
		};
		List<LocalDate> days = new ArrayList<>();
		for (LocalDate day = startDate; day.isBefore(endDate); day = day.plusDays(1)) {
			days.add(day);
		}
		return new PeriodWindow(
			period,
			startDate.atStartOfDay().toInstant(ZoneOffset.UTC),
			endDate.atStartOfDay().toInstant(ZoneOffset.UTC),
			List.copyOf(days)
		);
	}

	public boolean contains(Instant occurredAt) {
		return !occurredAt.isBefore(start) && occurredAt.isBefore(end);
	}

}
