package ke.uwezo.backend.overview;

import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class OverviewController {

	private final OverviewService overviewService;

	public OverviewController(OverviewService overviewService) {
		this.overviewService = overviewService;
	}

	@GetMapping("/api/businesses/{businessId}/cash-flow")
	OverviewService.CashFlowView cashFlow(
			@PathVariable UUID businessId,
			@RequestParam String period) {
		return overviewService.cashFlow(businessId, period);
	}

	@GetMapping("/api/businesses/{businessId}/health")
	OverviewService.HealthView health(
			@PathVariable UUID businessId,
			@RequestParam String period) {
		return overviewService.health(businessId, period);
	}

	@GetMapping("/api/businesses/{businessId}/dashboard")
	OverviewService.DashboardView dashboard(
			@PathVariable UUID businessId,
			@RequestParam String period) {
		return overviewService.dashboard(businessId, period);
	}

}
