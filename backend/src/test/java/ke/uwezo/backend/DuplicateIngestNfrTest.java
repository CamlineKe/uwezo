package ke.uwezo.backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(properties = "uwezo.sandbox.secret=test-only-secret")
@AutoConfigureMockMvc
class DuplicateIngestNfrTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Test
	void duplicateIngestDoesNotLoseOrModifyTheTransaction() throws Exception {
		String connectionId = IngestApiSupport.connectedMpesa(mockMvc, "nfr-dup");
		MvcResult first = IngestApiSupport.postCallback(
				mockMvc,
				"/api/callbacks/mpesa",
				connectionId,
				"nfr-1",
				"30.00",
				"outflow",
				"2027-01-01T08:00:00Z"
			)
			.andExpect(status().isCreated())
			.andReturn();
		String body = first.getResponse().getContentAsString();
		int start = body.indexOf("\"id\":\"") + 6;
		String transactionId = body.substring(start, body.indexOf('"', start));

		IngestApiSupport.postCallback(
				mockMvc,
				"/api/callbacks/mpesa",
				connectionId,
				"nfr-1",
				"31.00",
				"inflow",
				"2027-01-01T11:00:00Z"
			)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.id").value(transactionId))
			.andExpect(jsonPath("$.callbackReference").value("nfr-1"));

		Integer count = jdbcTemplate.queryForObject(
			"""
			SELECT COUNT(*)
			FROM "transaction"
			WHERE id = ?
			""",
			Integer.class,
			UUID.fromString(transactionId)
		);
		BigDecimal amount = jdbcTemplate.queryForObject(
			"""
			SELECT amount
			FROM "transaction"
			WHERE id = ?
			""",
			BigDecimal.class,
			UUID.fromString(transactionId)
		);
		assertEquals(1, count);
		assertEquals(0, new BigDecimal("30.00").compareTo(amount));
	}

}
