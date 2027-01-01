package ke.uwezo.backend.overview;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class IndicatorCalculator {

	public static final String MISSING = "N/A (Missing)";

	private IndicatorCalculator() {
	}

	public static List<Indicator> compute(PeriodWindow window, List<Movement> movements) {
		CashFlowTotals totals = CashFlowCalculator.totals(movements);
		Map<LocalDate, CashFlowTotals> byDay = CashFlowCalculator.byDay(window, movements);
		List<Indicator> indicators = new ArrayList<>();
		indicators.add(new Indicator("Liquidity", liquidity(movements, totals)));
		indicators.add(new Indicator("Stability", stability(window, movements, byDay)));
		indicators.add(new Indicator("Revenue consistency", revenueConsistency(window, byDay)));
		indicators.add(new Indicator("Expense sustainability", expenseSustainability(totals)));
		indicators.add(new Indicator("Debt burden", MISSING));
		return List.copyOf(indicators);
	}

	private static String liquidity(List<Movement> movements, CashFlowTotals totals) {
		if (movements.isEmpty()) {
			return MISSING;
		}
		return CashFlowCalculator.money(totals.net());
	}

	private static String stability(
			PeriodWindow window,
			List<Movement> movements,
			Map<LocalDate, CashFlowTotals> byDay) {
		if (daysWithData(byDay) == 0 || movements.isEmpty()) {
			return MISSING;
		}
		int nonNegative = 0;
		for (CashFlowTotals day : byDay.values()) {
			if (day.net().compareTo(BigDecimal.ZERO) >= 0) {
				nonNegative++;
			}
		}
		return ratio(nonNegative, window.days().size());
	}

	private static String revenueConsistency(PeriodWindow window, Map<LocalDate, CashFlowTotals> byDay) {
		if (window.days().isEmpty()) {
			return MISSING;
		}
		int inflowDays = 0;
		for (CashFlowTotals day : byDay.values()) {
			if (day.inflows().compareTo(BigDecimal.ZERO) > 0) {
				inflowDays++;
			}
		}
		return ratio(inflowDays, window.days().size());
	}

	private static String expenseSustainability(CashFlowTotals totals) {
		if (totals.inflows().compareTo(BigDecimal.ZERO) == 0) {
			return MISSING;
		}
		return totals.outflows().divide(totals.inflows(), 4, RoundingMode.HALF_UP).toPlainString();
	}

	private static int daysWithData(Map<LocalDate, CashFlowTotals> byDay) {
		int count = 0;
		for (CashFlowTotals day : byDay.values()) {
			if (day.inflows().compareTo(BigDecimal.ZERO) > 0 || day.outflows().compareTo(BigDecimal.ZERO) > 0) {
				count++;
			}
		}
		return count;
	}

	private static String ratio(int numerator, int denominator) {
		if (denominator == 0) {
			return MISSING;
		}
		return BigDecimal.valueOf(numerator)
			.divide(BigDecimal.valueOf(denominator), 4, RoundingMode.HALF_UP)
			.toPlainString();
	}

}
