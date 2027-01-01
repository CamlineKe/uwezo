package ke.uwezo.backend;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.Test;

import ke.uwezo.backend.overview.Indicator;
import ke.uwezo.backend.overview.IndicatorCalculator;
import ke.uwezo.backend.overview.Movement;
import ke.uwezo.backend.overview.Period;
import ke.uwezo.backend.overview.PeriodWindow;

class IndicatorPeriodTest {

	private static final Clock CLOCK = Clock.fixed(Instant.parse("2027-01-01T12:00:00Z"), ZoneOffset.UTC);

	@Test
	void revenueConsistencyUsesDaysInTheSelectedPeriod() {
		List<Movement> movements = List.of(
			new Movement(new BigDecimal("10.00"), "inflow", Instant.parse("2027-01-01T08:00:00Z")),
			new Movement(new BigDecimal("5.00"), "inflow", Instant.parse("2026-12-31T08:00:00Z"))
		);

		assertEquals("1.0000", revenue(Period.DAY, movements));
		assertEquals("0.2857", revenue(Period.WEEK, movements));
		assertEquals("0.0323", revenue(Period.MONTH, movements));
	}

	private static String revenue(Period period, List<Movement> movements) {
		PeriodWindow window = PeriodWindow.of(period, CLOCK);
		List<Movement> inside = movements.stream().filter(row -> window.contains(row.occurredAt())).toList();
		return IndicatorCalculator.compute(window, inside).stream()
			.filter(indicator -> "Revenue consistency".equals(indicator.name()))
			.map(Indicator::value)
			.findFirst()
			.orElseThrow();
	}

}
