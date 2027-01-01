package ke.uwezo.backend.profile;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ke.uwezo.backend.access.AccessService;
import ke.uwezo.backend.business.BusinessRecord;
import ke.uwezo.backend.business.BusinessRepository;
import ke.uwezo.backend.overview.CashFlowCalculator;
import ke.uwezo.backend.overview.CashFlowTotals;
import ke.uwezo.backend.overview.Indicator;
import ke.uwezo.backend.overview.IndicatorCalculator;
import ke.uwezo.backend.overview.Movement;
import ke.uwezo.backend.overview.Period;
import ke.uwezo.backend.overview.PeriodReadNotFoundException;
import ke.uwezo.backend.overview.PeriodReadRepository;
import ke.uwezo.backend.overview.PeriodWindow;
import ke.uwezo.backend.profile.ProfileRepository.SnapshotInsert;

@Service
public class ProfileService {

	private static final Logger log = LoggerFactory.getLogger(ProfileService.class);

	private final BusinessRepository businessRepository;
	private final PeriodReadRepository periodReadRepository;
	private final ProfileRepository profileRepository;
	private final Clock clock;

	public ProfileService(
			BusinessRepository businessRepository,
			PeriodReadRepository periodReadRepository,
			ProfileRepository profileRepository,
			Clock clock) {
		this.businessRepository = businessRepository;
		this.periodReadRepository = periodReadRepository;
		this.profileRepository = profileRepository;
		this.clock = clock;
	}

	@Transactional
	public ReadinessProfileRecord generate(UUID businessId, String periodValue) {
		UUID ownerId = AccessService.currentPrincipal().ownerId();
		BusinessRecord business = businessRepository.findByIdAndOwnerId(businessId, ownerId)
			.orElseThrow(PeriodReadNotFoundException::new);
		Period period = Period.parse(periodValue);
		PeriodWindow window = PeriodWindow.of(period, clock);
		List<Movement> movements = periodReadRepository.findMovements(businessId, window);
		CashFlowTotals totals = CashFlowCalculator.totals(movements);
		Map<String, String> indicatorValues = IndicatorCalculator.compute(window, movements).stream()
			.collect(Collectors.toMap(Indicator::name, Indicator::value));
		int transactionCount = movements.size();
		String status = transactionCount == 0 ? "Incomplete" : "Generated";
		Instant generatedAt = clock.instant();
		UUID profileId = UUID.randomUUID();

		ReadinessProfileRecord profile = profileRepository.insert(new SnapshotInsert(
			profileId,
			business.id(),
			business.name(),
			period.code(),
			transactionCount,
			totals.inflows(),
			totals.outflows(),
			totals.net(),
			parseNullableDecimal(indicatorValues.get("Liquidity")),
			parseNullableDecimal(indicatorValues.get("Stability")),
			parseNullableDecimal(indicatorValues.get("Revenue consistency")),
			parseNullableDecimal(indicatorValues.get("Expense sustainability")),
			parseNullableDecimal(indicatorValues.get("Debt burden")),
			status,
			generatedAt
		));

		log.atInfo()
			.addKeyValue("event", "profile.write")
			.addKeyValue("ownerId", ownerId)
			.addKeyValue("businessId", business.id())
			.addKeyValue("profileId", profile.id())
			.addKeyValue("status", profile.status())
			.addKeyValue("period", profile.period())
			.addKeyValue("transactionCount", profile.transactionCount())
			.log("Readiness profile generated");
		return profile;
	}

	@Transactional(readOnly = true)
	public List<ReadinessProfileRecord> list(UUID businessId) {
		UUID ownerId = AccessService.currentPrincipal().ownerId();
		businessRepository.findByIdAndOwnerId(businessId, ownerId)
			.orElseThrow(PeriodReadNotFoundException::new);
		List<ReadinessProfileRecord> profiles = profileRepository.findByBusinessId(businessId);
		log.atInfo()
			.addKeyValue("event", "profile.read")
			.addKeyValue("ownerId", ownerId)
			.addKeyValue("businessId", businessId)
			.addKeyValue("count", profiles.size())
			.log("Readiness profiles listed");
		return profiles;
	}

	@Transactional(readOnly = true)
	public ReadinessProfileRecord get(UUID profileId) {
		UUID ownerId = AccessService.currentPrincipal().ownerId();
		ReadinessProfileRecord profile = profileRepository.findByIdAndOwnerId(profileId, ownerId)
			.orElseThrow(PeriodReadNotFoundException::new);
		log.atInfo()
			.addKeyValue("event", "profile.read")
			.addKeyValue("ownerId", ownerId)
			.addKeyValue("businessId", profile.businessId())
			.addKeyValue("profileId", profile.id())
			.log("Readiness profile read");
		return profile;
	}

	private static BigDecimal parseNullableDecimal(String value) {
		if (value == null || IndicatorCalculator.MISSING.equals(value)) {
			return null;
		}
		return new BigDecimal(value);
	}

}
