package ke.uwezo.backend;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.Test;

import ke.uwezo.backend.overview.CashFlowCalculator;
import ke.uwezo.backend.overview.CashFlowTotals;
import ke.uwezo.backend.overview.Movement;
import ke.uwezo.backend.overview.Period;
import ke.uwezo.backend.overview.PeriodWindow;

class CashFlowPeriodTest {

	private static final Clock CLOCK = Clock.fixed(Instant.parse("2027-01-01T12:00:00Z"), ZoneOffset.UTC);

	@Test
	void dayWeekAndMonthKeepOnlyMovementsInsideThePeriod() {
		List<Movement> movements = List.of(
			movement("10.00", "inflow", "2027-01-01T08:00:00Z"),
			movement("4.00", "outflow", "2027-01-01T09:00:00Z"),
			movement("7.00", "inflow", "2026-12-31T08:00:00Z"),
			movement("3.00", "outflow", "2026-12-28T08:00:00Z")
		);

		assertTotals(Period.DAY, movements, "10.00", "4.00", "6.00");
		assertTotals(Period.WEEK, movements, "17.00", "7.00", "10.00");
		assertTotals(Period.MONTH, movements, "10.00", "4.00", "6.00");
	}

	@Test
	void emptyPeriodKeepsMeasuredZero() {
		CashFlowTotals totals = CashFlowCalculator.totals(List.of());
		assertEquals("0.00", CashFlowCalculator.money(totals.inflows()));
		assertEquals("0.00", CashFlowCalculator.money(totals.outflows()));
		assertEquals("0.00", CashFlowCalculator.money(totals.net()));
	}

	private static void assertTotals(
			Period period,
			List<Movement> movements,
			String inflows,
			String outflows,
			String net) {
		PeriodWindow window = PeriodWindow.of(period, CLOCK);
		List<Movement> inside = movements.stream().filter(row -> window.contains(row.occurredAt())).toList();
		CashFlowTotals totals = CashFlowCalculator.totals(inside);
		assertEquals(inflows, CashFlowCalculator.money(totals.inflows()));
		assertEquals(outflows, CashFlowCalculator.money(totals.outflows()));
		assertEquals(net, CashFlowCalculator.money(totals.net()));
	}

	private static Movement movement(String amount, String direction, String occurredAt) {
		return new Movement(new BigDecimal(amount), direction, Instant.parse(occurredAt));
	}

}
