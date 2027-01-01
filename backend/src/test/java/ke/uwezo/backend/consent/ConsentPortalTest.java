package ke.uwezo.backend.consent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import jakarta.servlet.http.Cookie;
import ke.uwezo.backend.access.InstitutionAccountRepository;

@SpringBootTest
@AutoConfigureMockMvc
class ConsentPortalTest {

	private static final UUID SANDBOX_BANK_ID = UUID.fromString("55555555-5555-5555-5555-555555555555");
	private static final UUID SANDBOX_SACCO_ID = UUID.fromString("66666666-6666-6666-6666-666666666666");
	private static final String TEST_PASS = "test-portal-pass-1";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private InstitutionAccountRepository institutionAccountRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private Clock clock;

	@Test
	void statusResolverDerivesEffectiveStatusFromTimestamps() {
		Instant now = Instant.parse("2027-01-01T10:00:00Z");
		assertEquals("Live", ConsentStatusResolver.resolve(now.plusSeconds(1), null, now));
		assertEquals("Expired", ConsentStatusResolver.resolve(now, null, now));
		assertEquals("Expired", ConsentStatusResolver.resolve(now.minusSeconds(1), null, now));
		assertEquals("Revoked", ConsentStatusResolver.resolve(now.minusSeconds(60), now, now));
		assertEquals("Revoked", ConsentStatusResolver.resolve(now.plusSeconds(60), now, now));
	}

	@Test
	void consentGrantConflictRevokeRegrantAndPortalIsolation() throws Exception {
		Session owner = registerOwner("consent-owner-" + UUID.randomUUID() + "@example.test");
		Session otherOwner = registerOwner("consent-other-" + UUID.randomUUID() + "@example.test");
		String bankEmail = "portal-bank-" + UUID.randomUUID() + "@example.test";
		String saccoEmail = "portal-sacco-" + UUID.randomUUID() + "@example.test";
		Session bank = loginInstitution(bankEmail, SANDBOX_BANK_ID);
		Session sacco = loginInstitution(saccoEmail, SANDBOX_SACCO_ID);

		try {
			mockMvc.perform(get("/api/institutions").secure(true).session(owner.httpSession()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].code").value("SANDBOX_BANK"))
				.andExpect(jsonPath("$[1].code").value("SANDBOX_SACCO"));

			UUID businessId = createBusiness(owner, "Consent Shop");
			UUID profileId = generateIncompleteProfile(owner, businessId);

			// Validation rejects missing/invalid duration or past expiresAt.
			grantConsent(owner, profileId, "{\"institutionId\":\"" + SANDBOX_BANK_ID + "\",\"purpose\":\"Working capital\"}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.type").value("validation"));
			grantConsent(owner, profileId, "{\"institutionId\":\"" + SANDBOX_BANK_ID + "\",\"purpose\":\"Working capital\",\"durationDays\":14}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.type").value("validation"));
			String pastExpiry = clock.instant().minus(Duration.ofHours(1)).toString();
			grantConsent(owner, profileId, "{\"institutionId\":\"" + SANDBOX_BANK_ID + "\",\"purpose\":\"Working capital\",\"expiresAt\":\"" + pastExpiry + "\"}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.type").value("validation"));

			// Grant Consent for SANDBOX_BANK (including Incomplete profile share).
			MvcResult bankConsentResult = grantConsent(
				owner,
				profileId,
				"{\"institutionId\":\"" + SANDBOX_BANK_ID + "\",\"purpose\":\"Readiness check\",\"durationDays\":30}"
			)
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.status").value("Live"))
				.andExpect(jsonPath("$.institutionName").value("Sandbox Bank"))
				.andReturn();
			UUID bankConsentId = UUID.fromString(jsonField(bankConsentResult.getResponse().getContentAsString(), "id"));

			// Duplicate live Consent returns 409 consent-conflict.
			grantConsent(
				owner,
				profileId,
				"{\"institutionId\":\"" + SANDBOX_BANK_ID + "\",\"purpose\":\"Duplicate\",\"durationDays\":7}"
			)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.type").value("consent-conflict"));

			// Portal isolation: SANDBOX_BANK reads profile (no raw Transactions); SANDBOX_SACCO blocked.
			MvcResult bankRead = mockMvc.perform(get("/api/portal/profiles/" + profileId).secure(true).session(bank.httpSession()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.consentId").value(bankConsentId.toString()))
				.andExpect(jsonPath("$.profile.status").value("Incomplete"))
				.andReturn();
			String bankBody = bankRead.getResponse().getContentAsString();
			assertFalse(bankBody.contains("callbackReference"));
			assertFalse(bankBody.contains("\"transactions\""));

			mockMvc.perform(get("/api/portal/profiles/" + profileId).secure(true).session(sacco.httpSession()))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.type").value("consent-required"));

			// Multi-institution: grant to SANDBOX_SACCO using explicit expiresAt.
			String futureExpiry = clock.instant().plus(Duration.ofDays(10)).toString();
			MvcResult saccoConsentResult = grantConsent(
				owner,
				profileId,
				"{\"institutionId\":\"" + SANDBOX_SACCO_ID + "\",\"purpose\":\"SACCO review\",\"expiresAt\":\"" + futureExpiry + "\"}"
			)
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.status").value("Live"))
				.andReturn();
			UUID saccoConsentId = UUID.fromString(jsonField(saccoConsentResult.getResponse().getContentAsString(), "id"));

			mockMvc.perform(get("/api/portal/profiles/" + profileId).secure(true).session(sacco.httpSession()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.consentId").value(saccoConsentId.toString()));

			// Cross-owner and cross-role isolation.
			mockMvc.perform(get("/api/businesses/" + businessId + "/consents").secure(true).session(otherOwner.httpSession()))
				.andExpect(status().isNotFound());
			revokeConsent(otherOwner, saccoConsentId).andExpect(status().isNotFound());
			grantConsent(
				bank,
				profileId,
				"{\"institutionId\":\"" + SANDBOX_BANK_ID + "\",\"purpose\":\"Blocked\",\"durationDays\":7}"
			).andExpect(status().isForbidden());
			revokeConsent(bank, bankConsentId).andExpect(status().isForbidden());

			// Revoke SANDBOX_SACCO Consent: portal closes immediately; double revoke returns 409.
			revokeConsent(owner, saccoConsentId)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("Revoked"))
				.andExpect(jsonPath("$.revokedAt").isNotEmpty());
			revokeConsent(owner, saccoConsentId)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.type").value("consent-conflict"));

			mockMvc.perform(get("/api/portal/profiles/" + profileId).secure(true).session(sacco.httpSession()))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.type").value("consent-required"));
			// SANDBOX_BANK live Consent stays unaffected.
			mockMvc.perform(get("/api/portal/profiles/" + profileId).secure(true).session(bank.httpSession()))
				.andExpect(status().isOk());

			// Re-grant after Revoked succeeds.
			grantConsent(
				owner,
				profileId,
				"{\"institutionId\":\"" + SANDBOX_SACCO_ID + "\",\"purpose\":\"Re-granted\",\"durationDays\":90}"
			)
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.status").value("Live"));
		}
		finally {
			cleanupOwner(owner.ownerId());
			cleanupOwner(otherOwner.ownerId());
			jdbcTemplate.update("DELETE FROM institution_account WHERE email IN (?, ?)", bankEmail, saccoEmail);
		}
	}

	@Test
	void expiredConsentDerivesExpiredBlocksPortalAndAllowsRegrant() throws Exception {
		Session owner = registerOwner("consent-exp-" + UUID.randomUUID() + "@example.test");
		String bankEmail = "portal-exp-" + UUID.randomUUID() + "@example.test";
		Session bank = loginInstitution(bankEmail, SANDBOX_BANK_ID);

		try {
			UUID businessId = createBusiness(owner, "Expiry Shop");
			UUID profileId = generateIncompleteProfile(owner, businessId);
			MvcResult granted = grantConsent(
				owner,
				profileId,
				"{\"institutionId\":\"" + SANDBOX_BANK_ID + "\",\"purpose\":\"Short check\",\"durationDays\":7}"
			)
				.andExpect(status().isCreated())
				.andReturn();
			UUID consentId = UUID.fromString(jsonField(granted.getResponse().getContentAsString(), "id"));

			// Simulate elapsed expiry with stored status still 'Live'.
			Instant pastGrant = clock.instant().minus(Duration.ofDays(8));
			Instant pastExpiry = clock.instant().minus(Duration.ofMinutes(5));
			jdbcTemplate.update(
				"UPDATE consent SET granted_at = ?, expires_at = ? WHERE id = ?",
				Timestamp.from(pastGrant),
				Timestamp.from(pastExpiry),
				consentId
			);

			mockMvc.perform(get("/api/businesses/" + businessId + "/consents").secure(true).session(owner.httpSession()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].id").value(consentId.toString()))
				.andExpect(jsonPath("$[0].status").value("Expired"));

			mockMvc.perform(get("/api/portal/profiles").secure(true).session(bank.httpSession()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$").isEmpty());

			mockMvc.perform(get("/api/portal/profiles/" + profileId).secure(true).session(bank.httpSession()))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.type").value("consent-required"));

			// Re-grant atomically expires elapsed row and inserts a fresh Live Consent.
			MvcResult renewed = grantConsent(
				owner,
				profileId,
				"{\"institutionId\":\"" + SANDBOX_BANK_ID + "\",\"purpose\":\"Renewed check\",\"durationDays\":30}"
			)
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.status").value("Live"))
				.andReturn();
			String renewedId = jsonField(renewed.getResponse().getContentAsString(), "id");

			mockMvc.perform(get("/api/portal/profiles/" + profileId).secure(true).session(bank.httpSession()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.consentId").value(renewedId));

			String priorStoredStatus = jdbcTemplate.queryForObject(
				"SELECT status FROM consent WHERE id = ?",
				String.class,
				consentId
			);
			assertEquals("Expired", priorStoredStatus);
		}
		finally {
			cleanupOwner(owner.ownerId());
			jdbcTemplate.update("DELETE FROM institution_account WHERE email = ?", bankEmail);
		}
	}

	private ResultActions grantConsent(Session session, UUID profileId, String json) throws Exception {
		return mockMvc.perform(post("/api/profiles/" + profileId + "/consents")
			.secure(true)
			.session(session.httpSession())
			.cookie(session.csrfCookie())
			.header("X-CSRF-TOKEN", session.csrfToken())
			.contentType(MediaType.APPLICATION_JSON)
			.content(json));
	}

	private ResultActions revokeConsent(Session session, UUID consentId) throws Exception {
		return mockMvc.perform(post("/api/consents/" + consentId + "/revoke")
			.secure(true)
			.session(session.httpSession())
			.cookie(session.csrfCookie())
			.header("X-CSRF-TOKEN", session.csrfToken()));
	}

	private UUID createBusiness(Session session, String name) throws Exception {
		MvcResult created = mockMvc.perform(post("/api/businesses")
				.secure(true)
				.session(session.httpSession())
				.cookie(session.csrfCookie())
				.header("X-CSRF-TOKEN", session.csrfToken())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"" + name + "\"}"))
			.andExpect(status().isCreated())
			.andReturn();
		return UUID.fromString(jsonField(created.getResponse().getContentAsString(), "id"));
	}

	private UUID generateIncompleteProfile(Session session, UUID businessId) throws Exception {
		MvcResult created = mockMvc.perform(post("/api/businesses/" + businessId + "/profiles")
				.secure(true)
				.session(session.httpSession())
				.cookie(session.csrfCookie())
				.header("X-CSRF-TOKEN", session.csrfToken())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"period\":\"month\"}"))
			.andExpect(status().isCreated())
			.andReturn();
		return UUID.fromString(jsonField(created.getResponse().getContentAsString(), "id"));
	}

	private Session registerOwner(String email) throws Exception {
		MvcResult result = mockMvc.perform(post("/api/auth/register")
				.secure(true)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"" + email + "\",\"password\":\"" + TEST_PASS + "\"}"))
			.andExpect(status().isCreated())
			.andReturn();
		return toSession(result, "ownerId");
	}

	private Session loginInstitution(String email, UUID institutionId) throws Exception {
		institutionAccountRepository.upsertByEmail(
			UUID.randomUUID(),
			email,
			passwordEncoder.encode(TEST_PASS),
			institutionId
		);
		MvcResult result = mockMvc.perform(post("/api/auth/login")
				.secure(true)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"" + email + "\",\"password\":\"" + TEST_PASS + "\"}"))
			.andExpect(status().isOk())
			.andReturn();
		return toSession(result, "institutionId");
	}

	private static Session toSession(MvcResult result, String idField) throws Exception {
		MockHttpSession httpSession = (MockHttpSession) result.getRequest().getSession(false);
		Cookie csrfCookie = result.getResponse().getCookie("XSRF-TOKEN");
		assertNotNull(httpSession);
		assertNotNull(csrfCookie);
		String body = result.getResponse().getContentAsString();
		return new Session(
			UUID.fromString(jsonField(body, idField)),
			httpSession,
			csrfCookie,
			jsonField(body, "csrfToken")
		);
	}

	private void cleanupOwner(UUID ownerId) {
		jdbcTemplate.update(
			"DELETE FROM consent WHERE business_id IN (SELECT id FROM business WHERE owner_id = ?)",
			ownerId
		);
		jdbcTemplate.update(
			"DELETE FROM financing_readiness_profile WHERE business_id IN (SELECT id FROM business WHERE owner_id = ?)",
			ownerId
		);
		jdbcTemplate.update(
			"DELETE FROM category WHERE business_id IN (SELECT id FROM business WHERE owner_id = ?)",
			ownerId
		);
		jdbcTemplate.update("DELETE FROM business WHERE owner_id = ?", ownerId);
		jdbcTemplate.update("DELETE FROM msme_owner WHERE id = ?", ownerId);
	}

	private static String jsonField(String body, String field) {
		String key = "\"" + field + "\":\"";
		int start = body.indexOf(key);
		if (start < 0) {
			throw new IllegalStateException("Missing JSON field " + field + " in " + body);
		}
		int valueStart = start + key.length();
		return body.substring(valueStart, body.indexOf('"', valueStart));
	}

	private record Session(UUID ownerId, MockHttpSession httpSession, Cookie csrfCookie, String csrfToken) {
	}

}
