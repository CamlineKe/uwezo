package ke.uwezo.backend.consent;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ke.uwezo.backend.access.AccessService;
import ke.uwezo.backend.api.ProblemWriter.FieldError;
import ke.uwezo.backend.business.BusinessRepository;
import ke.uwezo.backend.consent.ConsentRecord.ConsentGrantRequest;
import ke.uwezo.backend.consent.ConsentRecord.ConsentedProfileRecord;
import ke.uwezo.backend.consent.ConsentRecord.FinancialInstitutionRecord;
import ke.uwezo.backend.overview.PeriodReadNotFoundException;

@Service
public class ConsentService {

	private static final Logger log = LoggerFactory.getLogger(ConsentService.class);
	private static final Set<Integer> ALLOWED_DURATIONS = Set.of(7, 30, 90);

	private final BusinessRepository businessRepository;
	private final ConsentRepository consentRepository;
	private final Clock clock;

	public ConsentService(
			BusinessRepository businessRepository,
			ConsentRepository consentRepository,
			Clock clock) {
		this.businessRepository = businessRepository;
		this.consentRepository = consentRepository;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public List<FinancialInstitutionRecord> listInstitutions() {
		UUID ownerId = AccessService.currentPrincipal().ownerId();
		List<FinancialInstitutionRecord> institutions = consentRepository.listInstitutions();
		log.atInfo()
			.addKeyValue("event", "institution.list")
			.addKeyValue("ownerId", ownerId)
			.addKeyValue("count", institutions.size())
			.log("Institutions listed");
		return institutions;
	}

	@Transactional
	public ConsentRecord grant(UUID profileId, ConsentGrantRequest request) {
		UUID ownerId = AccessService.currentPrincipal().ownerId();
		UUID businessId = consentRepository.findProfileBusinessIdForOwner(profileId, ownerId)
			.orElseThrow(PeriodReadNotFoundException::new);
		FinancialInstitutionRecord institution = consentRepository.findInstitutionById(request.institutionId())
			.orElseThrow(PeriodReadNotFoundException::new);
		String purpose = request.purpose().trim();
		Instant now = clock.instant();
		Instant expiresAt = resolveExpiry(request.durationDays(), request.expiresAt(), now);

		consentRepository.expireElapsed(profileId, institution.id(), now);
		ConsentRecord created = consentRepository.insert(
			UUID.randomUUID(),
			businessId,
			profileId,
			institution,
			purpose,
			now,
			expiresAt
		);

		log.atInfo()
			.addKeyValue("event", "consent.grant")
			.addKeyValue("ownerId", ownerId)
			.addKeyValue("businessId", businessId)
			.addKeyValue("profileId", profileId)
			.addKeyValue("consentId", created.id())
			.addKeyValue("institutionId", institution.id())
			.addKeyValue("expiresAt", created.expiresAt())
			.log("Consent granted");
		return created;
	}

	@Transactional(readOnly = true)
	public List<ConsentRecord> listForBusiness(UUID businessId) {
		UUID ownerId = AccessService.currentPrincipal().ownerId();
		businessRepository.findByIdAndOwnerId(businessId, ownerId)
			.orElseThrow(PeriodReadNotFoundException::new);
		return consentRepository.findByBusinessId(businessId, clock.instant());
	}

	@Transactional
	public ConsentRecord revoke(UUID consentId) {
		UUID ownerId = AccessService.currentPrincipal().ownerId();
		Instant now = clock.instant();
		ConsentRecord existing = consentRepository.findByIdAndOwnerId(consentId, ownerId, now)
			.orElseThrow(PeriodReadNotFoundException::new);
		if (!"Live".equals(existing.status())) {
			throw new ConsentConflictException("Consent is already " + existing.status());
		}
		int updated = consentRepository.markRevoked(consentId, now);
		if (updated != 1) {
			throw new ConsentConflictException("Consent is no longer Live");
		}
		ConsentRecord revoked = new ConsentRecord(
			existing.id(),
			existing.businessId(),
			existing.profileId(),
			existing.institutionId(),
			existing.institutionName(),
			existing.purpose(),
			"Revoked",
			existing.grantedAt(),
			existing.expiresAt(),
			now
		);

		log.atInfo()
			.addKeyValue("event", "consent.revoke")
			.addKeyValue("ownerId", ownerId)
			.addKeyValue("businessId", revoked.businessId())
			.addKeyValue("profileId", revoked.profileId())
			.addKeyValue("consentId", revoked.id())
			.addKeyValue("institutionId", revoked.institutionId())
			.log("Consent revoked");
		return revoked;
	}

	@Transactional(readOnly = true)
	public List<ConsentedProfileRecord> listPortalProfiles() {
		UUID institutionId = AccessService.currentPrincipal().institutionId();
		List<ConsentedProfileRecord> profiles = consentRepository.findConsentedProfilesByInstitution(
			institutionId,
			clock.instant()
		);
		log.atInfo()
			.addKeyValue("event", "portal.list")
			.addKeyValue("institutionId", institutionId)
			.addKeyValue("count", profiles.size())
			.log("Portal profiles listed");
		return profiles;
	}

	@Transactional(readOnly = true)
	public ConsentedProfileRecord getPortalProfile(UUID profileId) {
		UUID institutionId = AccessService.currentPrincipal().institutionId();
		ConsentedProfileRecord consented = consentRepository.findConsentedProfile(
			profileId,
			institutionId,
			clock.instant()
		).orElseThrow(() -> {
			log.atInfo()
				.addKeyValue("event", "authz.denied")
				.addKeyValue("institutionId", institutionId)
				.addKeyValue("profileId", profileId)
				.log("Portal profile access denied without live Consent");
			return new ConsentRequiredException();
		});
		log.atInfo()
			.addKeyValue("event", "portal.read")
			.addKeyValue("institutionId", institutionId)
			.addKeyValue("profileId", profileId)
			.addKeyValue("consentId", consented.consentId())
			.log("Portal profile read");
		return consented;
	}

	private static Instant resolveExpiry(Integer durationDays, Instant explicitExpiry, Instant now) {
		boolean hasDays = durationDays != null;
		boolean hasExplicit = explicitExpiry != null;
		if (hasDays == hasExplicit) {
			throw new ConsentValidationException(
				"Provide either durationDays (7, 30, or 90) or expiresAt",
				List.of(new FieldError("durationDays", "invalid", "Select 7, 30, or 90 days, or an end date"))
			);
		}
		if (hasDays) {
			if (!ALLOWED_DURATIONS.contains(durationDays)) {
				throw new ConsentValidationException(
					"durationDays must be 7, 30, or 90",
					List.of(new FieldError("durationDays", "invalid", "Duration must be 7, 30, or 90 days"))
				);
			}
			return now.plus(Duration.ofDays(durationDays));
		}
		if (!explicitExpiry.isAfter(now)) {
			throw new ConsentValidationException(
				"expiresAt must be in the future",
				List.of(new FieldError("expiresAt", "invalid", "End date must be in the future"))
			);
		}
		return explicitExpiry;
	}

	public static final class ConsentRequiredException extends RuntimeException {
		public ConsentRequiredException() {
			super("Live Consent is required to read this profile");
		}
	}

	public static final class ConsentConflictException extends RuntimeException {
		public ConsentConflictException(String message) {
			super(message);
		}
	}

	public static final class ConsentValidationException extends RuntimeException {
		private final List<FieldError> errors;

		public ConsentValidationException(String message, List<FieldError> errors) {
			super(message);
			this.errors = List.copyOf(errors);
		}

		public List<FieldError> errors() {
			return errors;
		}
	}

}
