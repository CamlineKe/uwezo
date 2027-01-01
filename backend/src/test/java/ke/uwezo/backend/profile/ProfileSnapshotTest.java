package ke.uwezo.backend.profile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import jakarta.servlet.http.Cookie;
import ke.uwezo.backend.overview.Period;
import ke.uwezo.backend.overview.PeriodWindow;

@SpringBootTest
@AutoConfigureMockMvc
class ProfileSnapshotTest {

	private static final UUID MPESA_PROVIDER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
	private static final UUID MPESA_ACCOUNT_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private Clock clock;

	@Test
	void profileIncompleteWhenBusinessHasNoTransactions() throws Exception {
		Session session = register("profile-empty-" + UUID.randomUUID() + "@example.test");
		UUID businessId = createBusiness(session, "Empty Shop");
		try {
			MvcResult created = generateProfile(session, businessId, "month")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.businessId").value(businessId.toString()))
				.andExpect(jsonPath("$.businessName").value("Empty Shop"))
				.andExpect(jsonPath("$.period").value("month"))
				.andExpect(jsonPath("$.transactionCount").value(0))
				.andExpect(jsonPath("$.status").value("Incomplete"))
				.andExpect(jsonPath("$.cashFlow.inflows").value("0.00"))
				.andExpect(jsonPath("$.cashFlow.outflows").value("0.00"))
				.andExpect(jsonPath("$.cashFlow.net").value("0.00"))
				.andExpect(jsonPath("$.indicators[0].name").value("Liquidity"))
				.andExpect(jsonPath("$.indicators[0].value").value("N/A (Missing)"))
				.andExpect(jsonPath("$.indicators[4].name").value("Debt burden"))
				.andExpect(jsonPath("$.indicators[4].value").value("N/A (Missing)"))
				.andReturn();

			assertNoLendingDecisionFields(created.getResponse().getContentAsString());
		}
		finally {
			cleanupOwnerData(session.ownerId());
		}
	}

	@Test
	void profileGenerateImmutableAndVersionedNewestFirst() throws Exception {
		Session session = register("profile-ver-" + UUID.randomUUID() + "@example.test");
		Session otherOwner = register("profile-other-" + UUID.randomUUID() + "@example.test");
		UUID businessId = createBusiness(session, "Kiosk Alpha");
		UUID connectionId = insertConnection(businessId);
		Instant inWindow = PeriodWindow.of(Period.MONTH, clock).start().plusSeconds(60);

		try {
			insertTransaction(businessId, connectionId, new BigDecimal("100.00"), "inflow", inWindow, "ref-1");
			insertTransaction(businessId, connectionId, new BigDecimal("40.00"), "outflow", inWindow.plusSeconds(10), "ref-2");

			MvcResult v1Result = generateProfile(session, businessId, "month")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.status").value("Generated"))
				.andExpect(jsonPath("$.transactionCount").value(2))
				.andExpect(jsonPath("$.cashFlow.inflows").value("100.00"))
				.andExpect(jsonPath("$.cashFlow.outflows").value("40.00"))
				.andExpect(jsonPath("$.cashFlow.net").value("60.00"))
				.andExpect(jsonPath("$.indicators[0].name").value("Liquidity"))
				.andExpect(jsonPath("$.indicators[0].value").value("60.00"))
				.andExpect(jsonPath("$.indicators[3].name").value("Expense sustainability"))
				.andExpect(jsonPath("$.indicators[3].value").value("0.4000"))
				.andExpect(jsonPath("$.indicators[4].name").value("Debt burden"))
				.andExpect(jsonPath("$.indicators[4].value").value("N/A (Missing)"))
				.andReturn();

			String v1Body = v1Result.getResponse().getContentAsString();
			assertNoLendingDecisionFields(v1Body);
			String v1Id = jsonField(v1Body, "id");

			// Wait briefly so v2 receives a strictly newer generated_at timestamp.
			Thread.sleep(5);

			// Add a later Transaction; v1 snapshot must stay immutable.
			insertTransaction(businessId, connectionId, new BigDecimal("50.00"), "inflow", inWindow.plusSeconds(20), "ref-3");

			mockMvc.perform(get("/api/profiles/" + v1Id).secure(true).session(session.httpSession()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.transactionCount").value(2))
				.andExpect(jsonPath("$.cashFlow.inflows").value("100.00"))
				.andExpect(jsonPath("$.cashFlow.net").value("60.00"));

			MvcResult v2Result = generateProfile(session, businessId, "month")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.transactionCount").value(3))
				.andExpect(jsonPath("$.cashFlow.inflows").value("150.00"))
				.andExpect(jsonPath("$.cashFlow.net").value("110.00"))
				.andReturn();
			String v2Id = jsonField(v2Result.getResponse().getContentAsString(), "id");

			mockMvc.perform(get("/api/businesses/" + businessId + "/profiles").secure(true).session(session.httpSession()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].id").value(v2Id))
				.andExpect(jsonPath("$[0].transactionCount").value(3))
				.andExpect(jsonPath("$[1].id").value(v1Id))
				.andExpect(jsonPath("$[1].transactionCount").value(2));

			// Cross-owner isolation returns 404.
			mockMvc.perform(get("/api/profiles/" + v1Id).secure(true).session(otherOwner.httpSession()))
				.andExpect(status().isNotFound());
			mockMvc.perform(get("/api/businesses/" + businessId + "/profiles").secure(true).session(otherOwner.httpSession()))
				.andExpect(status().isNotFound());
			generateProfile(otherOwner, businessId, "month")
				.andExpect(status().isNotFound());

			// Confirm invalid period is rejected with 400 validation.
			generateProfile(session, businessId, "year")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.type").value("validation"));

			Integer count = jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM financing_readiness_profile WHERE business_id = ?",
				Integer.class,
				businessId
			);
			assertEquals(2, count);
		}
		finally {
			cleanupOwnerData(session.ownerId());
			cleanupOwnerData(otherOwner.ownerId());
		}
	}

	private org.springframework.test.web.servlet.ResultActions generateProfile(
			Session session,
			UUID businessId,
			String period) throws Exception {
		return mockMvc.perform(post("/api/businesses/" + businessId + "/profiles")
			.secure(true)
			.session(session.httpSession())
			.cookie(session.csrfCookie())
			.header("X-CSRF-TOKEN", session.csrfToken())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"period\":\"" + period + "\"}"));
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

	private UUID insertConnection(UUID businessId) {
		UUID connectionId = UUID.randomUUID();
		jdbcTemplate.update(
			"""
			INSERT INTO provider_connection (id, business_id, provider_id, account_id, status)
			VALUES (?, ?, ?, ?, 'Connected')
			""",
			connectionId,
			businessId,
			MPESA_PROVIDER_ID,
			MPESA_ACCOUNT_ID
		);
		return connectionId;
	}

	private void insertTransaction(
			UUID businessId,
			UUID connectionId,
			BigDecimal amount,
			String direction,
			Instant occurredAt,
			String callbackRef) {
		jdbcTemplate.update(
			"""
			INSERT INTO "transaction" (
			    id, business_id, provider_connection_id, amount, direction, occurred_at, callback_reference
			)
			VALUES (?, ?, ?, ?, ?, ?, ?)
			""",
			UUID.randomUUID(),
			businessId,
			connectionId,
			amount,
			direction,
			Timestamp.from(occurredAt),
			callbackRef
		);
	}

	private Session register(String email) throws Exception {
		MvcResult result = mockMvc.perform(post("/api/auth/register")
				.secure(true)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"" + email + "\",\"password\":\"password1\"}"))
			.andExpect(status().isCreated())
			.andReturn();
		MockHttpSession httpSession = (MockHttpSession) result.getRequest().getSession(false);
		Cookie csrfCookie = result.getResponse().getCookie("XSRF-TOKEN");
		assertNotNull(httpSession);
		assertNotNull(csrfCookie);
		String body = result.getResponse().getContentAsString();
		return new Session(
			UUID.fromString(jsonField(body, "ownerId")),
			httpSession,
			csrfCookie,
			jsonField(body, "csrfToken")
		);
	}

	private void cleanupOwnerData(UUID ownerId) {
		jdbcTemplate.update(
			"DELETE FROM financing_readiness_profile WHERE business_id IN (SELECT id FROM business WHERE owner_id = ?)",
			ownerId
		);
		jdbcTemplate.update(
			"DELETE FROM \"transaction\" WHERE business_id IN (SELECT id FROM business WHERE owner_id = ?)",
			ownerId
		);
		jdbcTemplate.update(
			"DELETE FROM provider_connection WHERE business_id IN (SELECT id FROM business WHERE owner_id = ?)",
			ownerId
		);
		jdbcTemplate.update(
			"DELETE FROM category WHERE business_id IN (SELECT id FROM business WHERE owner_id = ?)",
			ownerId
		);
		jdbcTemplate.update("DELETE FROM business WHERE owner_id = ?", ownerId);
		jdbcTemplate.update("DELETE FROM msme_owner WHERE id = ?", ownerId);
	}

	private static void assertNoLendingDecisionFields(String body) {
		for (String forbidden : List.of(
			"\"creditScore\"",
			"\"score\"",
			"\"decision\"",
			"\"lendingDecision\"",
			"\"approved\"",
			"\"loanAmount\"",
			"\"riskGrade\""
		)) {
			assertFalse(body.contains(forbidden), "Unexpected field in profile response: " + forbidden);
		}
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
