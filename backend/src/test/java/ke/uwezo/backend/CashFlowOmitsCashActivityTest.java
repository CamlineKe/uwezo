package ke.uwezo.backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

import ke.uwezo.backend.overview.CashFlowCalculator;
import ke.uwezo.backend.overview.CashFlowTotals;
import ke.uwezo.backend.overview.Movement;

class CashFlowOmitsCashActivityTest {

	@Test
	void cashFlowUsesRecordedTransactionsOnly() {
		List<Movement> recorded = List.of(
			new Movement(new BigDecimal("10.00"), "inflow", Instant.parse("2027-01-01T08:00:00Z")),
			new Movement(new BigDecimal("4.00"), "outflow", Instant.parse("2027-01-01T09:00:00Z"))
		);
		CashFlowTotals totals = CashFlowCalculator.totals(recorded);

		assertEquals("10.00", CashFlowCalculator.money(totals.inflows()));
		assertEquals("4.00", CashFlowCalculator.money(totals.outflows()));
		assertEquals("6.00", CashFlowCalculator.money(totals.net()));
		assertFalse(recorded.stream().anyMatch(row -> "cash".equals(row.direction())));
	}

}
