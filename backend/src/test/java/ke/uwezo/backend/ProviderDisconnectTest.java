package ke.uwezo.backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ProviderDisconnectTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Test
	void disconnectKeepsRecordedTransactions() throws Exception {
		ConnectApiSupport.Session session = ConnectApiSupport.register(
			mockMvc,
			ConnectApiSupport.uniqueEmail("disconnect")
		);
		String businessId = ConnectApiSupport.createBusiness(mockMvc, session, "Disconnect Shop");
		String connectionId = ConnectApiSupport.connect(mockMvc, session, businessId, "BANK", "0011223344");
		UUID transactionId = UUID.randomUUID();
		jdbcTemplate.update(
			"""
			INSERT INTO "transaction" (
				id, business_id, provider_connection_id, amount, direction, occurred_at, callback_reference
			)
			VALUES (?, ?, ?, ?, 'inflow', ?, ?)
			""",
			transactionId,
			UUID.fromString(businessId),
			UUID.fromString(connectionId),
			new BigDecimal("10.00"),
			OffsetDateTime.parse("2027-01-01T08:00:00Z"),
			"callback-keep"
		);

		mockMvc.perform(post("/api/connections/" + connectionId + "/disconnect")
				.secure(true)
				.session(session.httpSession())
				.cookie(session.csrfCookie())
				.header("X-CSRF-TOKEN", session.csrfToken()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("Disconnected"));

		Integer remaining = jdbcTemplate.queryForObject(
			"""
			SELECT COUNT(*)
			FROM "transaction"
			WHERE id = ?
			""",
			Integer.class,
			transactionId
		);
		assertEquals(1, remaining);
	}

}
