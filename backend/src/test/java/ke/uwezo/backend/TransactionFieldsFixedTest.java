package ke.uwezo.backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "uwezo.sandbox.secret=test-only-secret")
@AutoConfigureMockMvc
class TransactionFieldsFixedTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Test
	void duplicateCallbackKeepsIngestedFields() throws Exception {
		String connectionId = IngestApiSupport.connectedMpesa(mockMvc, "fixed");
		IngestApiSupport.postCallback(
				mockMvc,
				"/api/callbacks/mpesa",
				connectionId,
				"fixed-1",
				"18.00",
				"inflow",
				"2027-01-01T08:00:00Z"
			)
			.andExpect(status().isCreated());
		IngestApiSupport.postCallback(
				mockMvc,
				"/api/callbacks/mpesa",
				connectionId,
				"fixed-1",
				"99.00",
				"outflow",
				"2027-01-01T10:00:00Z"
			)
			.andExpect(status().isOk());

		BigDecimal amount = jdbcTemplate.queryForObject(
			"""
			SELECT amount
			FROM "transaction"
			WHERE provider_connection_id = ?
			  AND callback_reference = ?
			""",
			BigDecimal.class,
			UUID.fromString(connectionId),
			"fixed-1"
		);
		String direction = jdbcTemplate.queryForObject(
			"""
			SELECT direction
			FROM "transaction"
			WHERE provider_connection_id = ?
			  AND callback_reference = ?
			""",
			String.class,
			UUID.fromString(connectionId),
			"fixed-1"
		);
		assertEquals(0, new BigDecimal("18.00").compareTo(amount));
		assertEquals("inflow", direction);
	}

}
