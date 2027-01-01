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

class IndicatorMissingTest {

	private static final PeriodWindow DAY = PeriodWindow.of(
		Period.DAY,
		Clock.fixed(Instant.parse("2027-01-01T12:00:00Z"), ZoneOffset.UTC)
	);

	@Test
	void missingSourcesShowNotAvailableAndMeasuredZeroStaysZero() {
		List<Indicator> empty = IndicatorCalculator.compute(DAY, List.of());
		assertEquals("N/A (Missing)", value(empty, "Liquidity"));
		assertEquals("N/A (Missing)", value(empty, "Stability"));
		assertEquals("0.0000", value(empty, "Revenue consistency"));
		assertEquals("N/A (Missing)", value(empty, "Expense sustainability"));
		assertEquals("N/A (Missing)", value(empty, "Debt burden"));

		List<Indicator> outflowOnly = IndicatorCalculator.compute(
			DAY,
			List.of(new Movement(new BigDecimal("4.00"), "outflow", Instant.parse("2027-01-01T09:00:00Z")))
		);
		assertEquals("-4.00", value(outflowOnly, "Liquidity"));
		assertEquals("0.0000", value(outflowOnly, "Stability"));
		assertEquals("N/A (Missing)", value(outflowOnly, "Expense sustainability"));
	}

	private static String value(List<Indicator> indicators, String name) {
		return indicators.stream()
			.filter(indicator -> name.equals(indicator.name()))
			.map(Indicator::value)
			.findFirst()
			.orElseThrow();
	}

}
