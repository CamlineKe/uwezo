package ke.uwezo.backend.profile;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import ke.uwezo.backend.overview.Indicator;
import ke.uwezo.backend.overview.OverviewService.CashFlowView;

public record ReadinessProfileRecord(
		UUID id,
		UUID businessId,
		String businessName,
		String period,
		int transactionCount,
		String status,
		CashFlowView cashFlow,
		List<Indicator> indicators,
		Instant generatedAt) {
}
