package ke.uwezo.backend.s2;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class S2SchemaMigrationTest {

	private static final UUID SANDBOX_BANK_ID = UUID.fromString("55555555-5555-5555-5555-555555555555");

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Test
	void flywayAppliesS1AndS2Migrations() {
		Integer applied = jdbcTemplate.queryForObject(
			"""
			SELECT COUNT(*)
			FROM flyway_schema_history
			WHERE success = TRUE
			  AND version IN ('1', '2', '3', '4', '5')
			""",
			Integer.class
		);
		assertEquals(5, applied);
	}

	@Test
	void s2TablesAndSeededInstitutionsExist() {
		Integer tableCount = jdbcTemplate.queryForObject(
			"""
			SELECT COUNT(*)
			FROM information_schema.tables
			WHERE table_schema = 'public'
			  AND table_name IN (
			      'financial_institution',
			      'institution_account',
			      'financing_readiness_profile',
			      'consent'
			  )
			""",
			Integer.class
		);
		assertEquals(4, tableCount);

		Integer seeded = jdbcTemplate.queryForObject(
			"""
			SELECT COUNT(*)
			FROM financial_institution
			WHERE code IN ('SANDBOX_BANK', 'SANDBOX_SACCO')
			""",
			Integer.class
		);
		assertEquals(2, seeded);
	}

	@Test
	void msmeOwnerSchemaStaysUnchanged() {
		List<String> columns = jdbcTemplate.queryForList(
			"""
			SELECT column_name
			FROM information_schema.columns
			WHERE table_schema = 'public'
			  AND table_name = 'msme_owner'
			ORDER BY ordinal_position
			""",
			String.class
		);
		assertEquals(List.of("id", "email", "password_hash", "role"), columns);
	}

	@Test
	void partialUniqueIndexExistsOnLiveConsent() {
		String indexDef = jdbcTemplate.queryForObject(
			"""
			SELECT indexdef
			FROM pg_indexes
			WHERE schemaname = 'public'
			  AND tablename = 'consent'
			  AND indexname = 'uq_consent_live'
			""",
			String.class
		);
		assertTrue(indexDef != null && indexDef.contains("UNIQUE INDEX uq_consent_live"));
		assertTrue(indexDef.contains("profile_id") && indexDef.contains("institution_id"));
		assertTrue(indexDef.contains("Live"));
	}

	@Test
	void consentConstraintsAndReinsertAfterExpired() {
		UUID ownerId = UUID.randomUUID();
		UUID businessId = UUID.randomUUID();
		UUID profileId = UUID.randomUUID();
		UUID firstConsentId = UUID.randomUUID();
		UUID duplicateConsentId = UUID.randomUUID();
		UUID renewedConsentId = UUID.randomUUID();
		UUID invalidWindowConsentId = UUID.randomUUID();
		Instant grantedAt = Instant.parse("2027-01-01T08:00:00Z");
		Instant expiresAt = Instant.parse("2027-01-31T08:00:00Z");

		try {
			jdbcTemplate.update(
				"INSERT INTO msme_owner (id, email, password_hash, role) VALUES (?, ?, ?, ?)",
				ownerId,
				"s2-schema-" + ownerId + "@example.test",
				"hash-placeholder",
				"MSME_OWNER"
			);
			jdbcTemplate.update(
				"INSERT INTO business (id, owner_id, name) VALUES (?, ?, ?)",
				businessId,
				ownerId,
				"Schema Test Business"
			);
			jdbcTemplate.update(
				"""
				INSERT INTO financing_readiness_profile (
				    id, business_id, business_name, period, transaction_count,
				    inflows, outflows, net, status, generated_at
				)
				VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
				""",
				profileId,
				businessId,
				"Schema Test Business",
				"month",
				0,
				BigDecimal.ZERO,
				BigDecimal.ZERO,
				BigDecimal.ZERO,
				"Incomplete",
				Timestamp.from(grantedAt)
			);

			assertThrows(
				DataIntegrityViolationException.class,
				() -> jdbcTemplate.update(
					"""
					INSERT INTO consent (
					    id, business_id, profile_id, institution_id, purpose,
					    status, granted_at, expires_at
					)
					VALUES (?, ?, ?, ?, ?, ?, ?, ?)
					""",
					invalidWindowConsentId,
					businessId,
					profileId,
					SANDBOX_BANK_ID,
					"Readiness check",
					"Live",
					Timestamp.from(expiresAt),
					Timestamp.from(grantedAt)
				)
			);

			jdbcTemplate.update(
				"""
				INSERT INTO consent (
				    id, business_id, profile_id, institution_id, purpose,
				    status, granted_at, expires_at
				)
				VALUES (?, ?, ?, ?, ?, ?, ?, ?)
				""",
				firstConsentId,
				businessId,
				profileId,
				SANDBOX_BANK_ID,
				"Readiness check",
				"Live",
				Timestamp.from(grantedAt),
				Timestamp.from(expiresAt)
			);

			assertThrows(
				DataIntegrityViolationException.class,
				() -> jdbcTemplate.update(
					"""
					INSERT INTO consent (
					    id, business_id, profile_id, institution_id, purpose,
					    status, granted_at, expires_at
					)
					VALUES (?, ?, ?, ?, ?, ?, ?, ?)
					""",
					duplicateConsentId,
					businessId,
					profileId,
					SANDBOX_BANK_ID,
					"Duplicate grant",
					"Live",
					Timestamp.from(grantedAt),
					Timestamp.from(expiresAt)
				)
			);

			jdbcTemplate.update(
				"UPDATE consent SET status = 'Expired' WHERE id = ?",
				firstConsentId
			);

			jdbcTemplate.update(
				"""
				INSERT INTO consent (
				    id, business_id, profile_id, institution_id, purpose,
				    status, granted_at, expires_at
				)
				VALUES (?, ?, ?, ?, ?, ?, ?, ?)
				""",
				renewedConsentId,
				businessId,
				profileId,
				SANDBOX_BANK_ID,
				"Renewed readiness check",
				"Live",
				Timestamp.from(grantedAt),
				Timestamp.from(expiresAt)
			);

			Integer consentCount = jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM consent WHERE profile_id = ? AND institution_id = ?",
				Integer.class,
				profileId,
				SANDBOX_BANK_ID
			);
			assertEquals(2, consentCount);
		}
		finally {
			jdbcTemplate.update("DELETE FROM consent WHERE business_id = ?", businessId);
			jdbcTemplate.update("DELETE FROM financing_readiness_profile WHERE business_id = ?", businessId);
			jdbcTemplate.update("DELETE FROM business WHERE id = ?", businessId);
			jdbcTemplate.update("DELETE FROM msme_owner WHERE id = ?", ownerId);
		}
	}

	@Test
	void institutionAccountAndProfileChecksEnforced() {
		UUID badAccountId = UUID.randomUUID();
		assertThrows(
			DataIntegrityViolationException.class,
			() -> jdbcTemplate.update(
				"""
				INSERT INTO institution_account (id, email, password_hash, institution_id, role)
				VALUES (?, ?, ?, ?, ?)
				""",
				badAccountId,
				"bad-role-" + badAccountId + "@example.test",
				"hash-placeholder",
				SANDBOX_BANK_ID,
				"MSME_OWNER"
			)
		);

		UUID ownerId = UUID.randomUUID();
		UUID businessId = UUID.randomUUID();
		Instant generatedAt = Instant.parse("2027-01-01T08:00:00Z");
		try {
			jdbcTemplate.update(
				"INSERT INTO msme_owner (id, email, password_hash, role) VALUES (?, ?, ?, ?)",
				ownerId,
				"s2-check-" + ownerId + "@example.test",
				"hash-placeholder",
				"MSME_OWNER"
			);
			jdbcTemplate.update(
				"INSERT INTO business (id, owner_id, name) VALUES (?, ?, ?)",
				businessId,
				ownerId,
				"Check Test Business"
			);
			assertThrows(
				DataIntegrityViolationException.class,
				() -> jdbcTemplate.update(
					"""
					INSERT INTO financing_readiness_profile (
					    id, business_id, business_name, period, transaction_count,
					    inflows, outflows, net, status, generated_at
					)
					VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
					""",
					UUID.randomUUID(),
					businessId,
					"Check Test Business",
					"month",
					-1,
					BigDecimal.ZERO,
					BigDecimal.ZERO,
					BigDecimal.ZERO,
					"Incomplete",
					Timestamp.from(generatedAt)
				)
			);
			assertThrows(
				DataIntegrityViolationException.class,
				() -> jdbcTemplate.update(
					"""
					INSERT INTO financing_readiness_profile (
					    id, business_id, business_name, period, transaction_count,
					    inflows, outflows, net, status, generated_at
					)
					VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
					""",
					UUID.randomUUID(),
					businessId,
					"Check Test Business",
					"month",
					0,
					BigDecimal.ZERO,
					BigDecimal.ZERO,
					BigDecimal.ZERO,
					"Approved",
					Timestamp.from(generatedAt)
				)
			);
		}
		finally {
			jdbcTemplate.update("DELETE FROM financing_readiness_profile WHERE business_id = ?", businessId);
			jdbcTemplate.update("DELETE FROM business WHERE id = ?", businessId);
			jdbcTemplate.update("DELETE FROM msme_owner WHERE id = ?", ownerId);
		}
	}

}
