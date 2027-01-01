package ke.uwezo.backend.overview;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ke.uwezo.backend.access.AccessService;
import ke.uwezo.backend.business.BusinessRepository;

@Service
public class OverviewService {

	private final BusinessRepository businessRepository;
	private final PeriodReadRepository periodReadRepository;
	private final Clock clock;

	public OverviewService(
			BusinessRepository businessRepository,
			PeriodReadRepository periodReadRepository,
			Clock clock) {
		this.businessRepository = businessRepository;
		this.periodReadRepository = periodReadRepository;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public CashFlowView cashFlow(UUID businessId, String periodValue) {
		PeriodSnapshot snapshot = snapshot(businessId, periodValue);
		return snapshot.cashFlow();
	}

	@Transactional(readOnly = true)
	public HealthView health(UUID businessId, String periodValue) {
		PeriodSnapshot snapshot = snapshot(businessId, periodValue);
		return snapshot.health();
	}

	@Transactional(readOnly = true)
	public DashboardView dashboard(UUID businessId, String periodValue) {
		PeriodSnapshot snapshot = snapshot(businessId, periodValue);
		return new DashboardView(snapshot.cashFlow(), snapshot.health(), snapshot.staleProviders());
	}

	private PeriodSnapshot snapshot(UUID businessId, String periodValue) {
		requireOwnedBusiness(businessId);
		Period period = Period.parse(periodValue);
		PeriodWindow window = PeriodWindow.of(period, clock);
		List<Movement> movements = periodReadRepository.findMovements(businessId, window);
		CashFlowTotals totals = CashFlowCalculator.totals(movements);
		CashFlowView cashFlow = new CashFlowView(
			period.code(),
			CashFlowCalculator.money(totals.inflows()),
			CashFlowCalculator.money(totals.outflows()),
			CashFlowCalculator.money(totals.net())
		);
		HealthView health = new HealthView(period.code(), IndicatorCalculator.compute(window, movements));
		List<String> staleProviders = periodReadRepository.findStaleProviderCodes(businessId);
		return new PeriodSnapshot(cashFlow, health, staleProviders);
	}

	private void requireOwnedBusiness(UUID businessId) {
		businessRepository
			.findByIdAndOwnerId(businessId, AccessService.currentPrincipal().ownerId())
			.orElseThrow(PeriodReadNotFoundException::new);
	}

	public record CashFlowView(String period, String inflows, String outflows, String net) {
	}

	public record HealthView(String period, List<Indicator> indicators) {
	}

	public record DashboardView(CashFlowView cashFlow, HealthView health, List<String> staleProviders) {
	}

	private record PeriodSnapshot(CashFlowView cashFlow, HealthView health, List<String> staleProviders) {
	}

}
