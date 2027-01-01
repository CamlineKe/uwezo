package ke.uwezo.backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "uwezo.sandbox.secret=test-only-secret")
@AutoConfigureMockMvc
class CallbackIdentityTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Test
	void identityIsConnectionPlusCallbackReference() throws Exception {
		String connectionId = IngestApiSupport.connectedMpesa(mockMvc, "identity");
		IngestApiSupport.postCallback(
				mockMvc,
				"/api/callbacks/mpesa",
				connectionId,
				"id-a",
				"20.00",
				"inflow",
				"2027-01-01T08:00:00Z"
			)
			.andExpect(status().isCreated());
		IngestApiSupport.postCallback(
				mockMvc,
				"/api/callbacks/mpesa",
				connectionId,
				"id-b",
				"20.00",
				"inflow",
				"2027-01-01T08:00:00Z"
			)
			.andExpect(status().isCreated());

		Integer count = jdbcTemplate.queryForObject(
			"""
			SELECT COUNT(*)
			FROM "transaction"
			WHERE provider_connection_id = ?
			""",
			Integer.class,
			UUID.fromString(connectionId)
		);
		assertEquals(2, count);
	}

}
