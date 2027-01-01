package ke.uwezo.backend.overview;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CashFlowCalculator {

	private CashFlowCalculator() {
	}

	public static CashFlowTotals totals(List<Movement> movements) {
		BigDecimal inflows = BigDecimal.ZERO;
		BigDecimal outflows = BigDecimal.ZERO;
		for (Movement movement : movements) {
			if ("inflow".equals(movement.direction())) {
				inflows = inflows.add(movement.amount());
			} else if ("outflow".equals(movement.direction())) {
				outflows = outflows.add(movement.amount());
			}
		}
		return new CashFlowTotals(inflows, outflows, inflows.subtract(outflows));
	}

	public static Map<LocalDate, CashFlowTotals> byDay(PeriodWindow window, List<Movement> movements) {
		Map<LocalDate, CashFlowTotals> rows = new LinkedHashMap<>();
		for (LocalDate day : window.days()) {
			rows.put(day, new CashFlowTotals(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO));
		}
		for (Movement movement : movements) {
			LocalDate day = movement.occurredAt().atZone(ZoneOffset.UTC).toLocalDate();
			CashFlowTotals current = rows.get(day);
			if (current == null) {
				continue;
			}
			BigDecimal inflows = current.inflows();
			BigDecimal outflows = current.outflows();
			if ("inflow".equals(movement.direction())) {
				inflows = inflows.add(movement.amount());
			} else if ("outflow".equals(movement.direction())) {
				outflows = outflows.add(movement.amount());
			}
			rows.put(day, new CashFlowTotals(inflows, outflows, inflows.subtract(outflows)));
		}
		return rows;
	}

	public static String money(BigDecimal amount) {
		return amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
	}

}
