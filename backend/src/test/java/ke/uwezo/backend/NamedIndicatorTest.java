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

class NamedIndicatorTest {

	@Test
	void healthReturnsTheFiveNamedIndicators() {
		PeriodWindow window = PeriodWindow.of(
			Period.DAY,
			Clock.fixed(Instant.parse("2027-01-01T12:00:00Z"), ZoneOffset.UTC)
		);
		List<Indicator> indicators = IndicatorCalculator.compute(
			window,
			List.of(
				new Movement(new BigDecimal("10.00"), "inflow", Instant.parse("2027-01-01T08:00:00Z")),
				new Movement(new BigDecimal("4.00"), "outflow", Instant.parse("2027-01-01T09:00:00Z"))
			)
		);

		assertEquals(5, indicators.size());
		assertEquals("Liquidity", indicators.get(0).name());
		assertEquals("6.00", indicators.get(0).value());
		assertEquals("Stability", indicators.get(1).name());
		assertEquals("1.0000", indicators.get(1).value());
		assertEquals("Revenue consistency", indicators.get(2).name());
		assertEquals("1.0000", indicators.get(2).value());
		assertEquals("Expense sustainability", indicators.get(3).name());
		assertEquals("0.4000", indicators.get(3).value());
		assertEquals("Debt burden", indicators.get(4).name());
		assertEquals("N/A (Missing)", indicators.get(4).value());
	}

}
