package ke.uwezo.backend.consent;

import java.time.Instant;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import ke.uwezo.backend.profile.ReadinessProfileRecord;

public record ConsentRecord(
		UUID id,
		UUID businessId,
		UUID profileId,
		UUID institutionId,
		String institutionName,
		String purpose,
		String status,
		Instant grantedAt,
		Instant expiresAt,
		Instant revokedAt) {

	public record FinancialInstitutionRecord(UUID id, String code, String name) {
	}

	public record ConsentGrantRequest(
			@NotNull UUID institutionId,
			@NotBlank String purpose,
			Integer durationDays,
			Instant expiresAt) {
	}

	public record ConsentedProfileRecord(
			UUID consentId,
			String purpose,
			Instant expiresAt,
			ReadinessProfileRecord profile) {
	}

}
