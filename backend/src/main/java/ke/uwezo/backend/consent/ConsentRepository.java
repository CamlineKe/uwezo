package ke.uwezo.backend.consent;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import ke.uwezo.backend.consent.ConsentRecord.ConsentedProfileRecord;
import ke.uwezo.backend.consent.ConsentRecord.FinancialInstitutionRecord;
import ke.uwezo.backend.consent.ConsentService.ConsentConflictException;
import ke.uwezo.backend.profile.ProfileRepository;
import ke.uwezo.backend.profile.ReadinessProfileRecord;

@Repository
public class ConsentRepository {

	private final JdbcTemplate jdbcTemplate;

	public ConsentRepository(JdbcTemplate jdbcTemplate) {
		this.jdbcTemplate = jdbcTemplate;
	}

	public List<FinancialInstitutionRecord> listInstitutions() {
		return jdbcTemplate.query(
			"""
			SELECT id, code, name
			FROM financial_institution
			ORDER BY name, code
			""",
			(rs, rowNum) -> new FinancialInstitutionRecord(
				rs.getObject("id", UUID.class),
				rs.getString("code"),
				rs.getString("name")
			)
		);
	}

	public Optional<FinancialInstitutionRecord> findInstitutionById(UUID institutionId) {
		return jdbcTemplate.query(
			"""
			SELECT id, code, name
			FROM financial_institution
			WHERE id = ?
			""",
			(rs, rowNum) -> new FinancialInstitutionRecord(
				rs.getObject("id", UUID.class),
				rs.getString("code"),
				rs.getString("name")
			),
			institutionId
		).stream().findFirst();
	}

	public Optional<UUID> findProfileBusinessIdForOwner(UUID profileId, UUID ownerId) {
		return jdbcTemplate.query(
			"""
			SELECT p.business_id
			FROM financing_readiness_profile p
			JOIN business b ON b.id = p.business_id
			WHERE p.id = ?
			  AND b.owner_id = ?
			""",
			(rs, rowNum) -> rs.getObject("business_id", UUID.class),
			profileId,
			ownerId
		).stream().findFirst();
	}

	public int expireElapsed(UUID profileId, UUID institutionId, Instant now) {
		return jdbcTemplate.update(
			"""
			UPDATE consent
			SET status = 'Expired'
			WHERE profile_id = ?
			  AND institution_id = ?
			  AND status = 'Live'
			  AND expires_at <= ?
			""",
			profileId,
			institutionId,
			OffsetDateTime.ofInstant(now, ZoneOffset.UTC)
		);
	}

	public ConsentRecord insert(
			UUID id,
			UUID businessId,
			UUID profileId,
			FinancialInstitutionRecord institution,
			String purpose,
			Instant grantedAt,
			Instant expiresAt) {
		try {
			jdbcTemplate.update(
				"""
				INSERT INTO consent (
				    id, business_id, profile_id, institution_id, purpose,
				    status, granted_at, expires_at
				)
				VALUES (?, ?, ?, ?, ?, 'Live', ?, ?)
				""",
				id,
				businessId,
				profileId,
				institution.id(),
				purpose,
				OffsetDateTime.ofInstant(grantedAt, ZoneOffset.UTC),
				OffsetDateTime.ofInstant(expiresAt, ZoneOffset.UTC)
			);
		}
		catch (DuplicateKeyException ex) {
			throw new ConsentConflictException("Live Consent already exists for this profile and institution");
		}
		return new ConsentRecord(
			id,
			businessId,
			profileId,
			institution.id(),
			institution.name(),
			purpose,
			"Live",
			grantedAt,
			expiresAt,
			null
		);
	}

	public List<ConsentRecord> findByBusinessId(UUID businessId, Instant now) {
		return jdbcTemplate.query(
			"""
			SELECT c.id, c.business_id, c.profile_id, c.institution_id, i.name AS institution_name,
			       c.purpose, c.granted_at, c.expires_at, c.revoked_at
			FROM consent c
			JOIN financial_institution i ON i.id = c.institution_id
			WHERE c.business_id = ?
			ORDER BY c.granted_at DESC, c.id DESC
			""",
			(rs, rowNum) -> mapConsent(rs, now),
			businessId
		);
	}

	public Optional<ConsentRecord> findByIdAndOwnerId(UUID consentId, UUID ownerId, Instant now) {
		return jdbcTemplate.query(
			"""
			SELECT c.id, c.business_id, c.profile_id, c.institution_id, i.name AS institution_name,
			       c.purpose, c.granted_at, c.expires_at, c.revoked_at
			FROM consent c
			JOIN business b ON b.id = c.business_id
			JOIN financial_institution i ON i.id = c.institution_id
			WHERE c.id = ?
			  AND b.owner_id = ?
			""",
			(rs, rowNum) -> mapConsent(rs, now),
			consentId,
			ownerId
		).stream().findFirst();
	}

	public int markRevoked(UUID consentId, Instant revokedAt) {
		return jdbcTemplate.update(
			"""
			UPDATE consent
			SET status = 'Revoked',
			    revoked_at = ?
			WHERE id = ?
			  AND status = 'Live'
			  AND revoked_at IS NULL
			""",
			OffsetDateTime.ofInstant(revokedAt, ZoneOffset.UTC),
			consentId
		);
	}

	public List<ConsentedProfileRecord> findConsentedProfilesByInstitution(UUID institutionId, Instant now) {
		return jdbcTemplate.query(
			"""
			SELECT c.id AS consent_id, c.purpose, c.expires_at,
			       p.id, p.business_id, p.business_name, p.period, p.transaction_count,
			       p.inflows, p.outflows, p.net,
			       p.liquidity, p.stability, p.revenue_consistency, p.expense_sustainability, p.debt_burden,
			       p.status, p.generated_at
			FROM consent c
			JOIN financing_readiness_profile p ON p.id = c.profile_id
			WHERE c.institution_id = ?
			  AND c.status = 'Live'
			  AND c.revoked_at IS NULL
			  AND c.expires_at > ?
			ORDER BY c.granted_at DESC, c.id DESC
			""",
			ConsentRepository::mapConsentedProfile,
			institutionId,
			OffsetDateTime.ofInstant(now, ZoneOffset.UTC)
		);
	}

	public Optional<ConsentedProfileRecord> findConsentedProfile(UUID profileId, UUID institutionId, Instant now) {
		return jdbcTemplate.query(
			"""
			SELECT c.id AS consent_id, c.purpose, c.expires_at,
			       p.id, p.business_id, p.business_name, p.period, p.transaction_count,
			       p.inflows, p.outflows, p.net,
			       p.liquidity, p.stability, p.revenue_consistency, p.expense_sustainability, p.debt_burden,
			       p.status, p.generated_at
			FROM consent c
			JOIN financing_readiness_profile p ON p.id = c.profile_id
			WHERE c.profile_id = ?
			  AND c.institution_id = ?
			  AND c.status = 'Live'
			  AND c.revoked_at IS NULL
			  AND c.expires_at > ?
			""",
			ConsentRepository::mapConsentedProfile,
			profileId,
			institutionId,
			OffsetDateTime.ofInstant(now, ZoneOffset.UTC)
		).stream().findFirst();
	}

	private static ConsentRecord mapConsent(ResultSet rs, Instant now) throws SQLException {
		Instant grantedAt = rs.getObject("granted_at", OffsetDateTime.class).toInstant();
		Instant expiresAt = rs.getObject("expires_at", OffsetDateTime.class).toInstant();
		OffsetDateTime revokedTs = rs.getObject("revoked_at", OffsetDateTime.class);
		Instant revokedAt = revokedTs != null ? revokedTs.toInstant() : null;
		String effectiveStatus = ConsentStatusResolver.resolve(expiresAt, revokedAt, now);
		return new ConsentRecord(
			rs.getObject("id", UUID.class),
			rs.getObject("business_id", UUID.class),
			rs.getObject("profile_id", UUID.class),
			rs.getObject("institution_id", UUID.class),
			rs.getString("institution_name"),
			rs.getString("purpose"),
			effectiveStatus,
			grantedAt,
			expiresAt,
			revokedAt
		);
	}

	private static ConsentedProfileRecord mapConsentedProfile(ResultSet rs, int rowNum) throws SQLException {
		ReadinessProfileRecord profile = ProfileRepository.mapRow(rs, rowNum);
		return new ConsentedProfileRecord(
			rs.getObject("consent_id", UUID.class),
			rs.getString("purpose"),
			rs.getObject("expires_at", OffsetDateTime.class).toInstant(),
			profile
		);
	}

}
