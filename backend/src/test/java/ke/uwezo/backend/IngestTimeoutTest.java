package ke.uwezo.backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
	"uwezo.sandbox.secret=test-only-secret",
	"uwezo.ingest.wait=200ms",
	"uwezo.ingest.adapter-delay=1s"
})
@AutoConfigureMockMvc
class IngestTimeoutTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Test
	void expiredWaitRejectsCallbackAndMarksStale() throws Exception {
		String connectionId = IngestApiSupport.connectedMpesa(mockMvc, "timeout");

		IngestApiSupport.postCallback(
				mockMvc,
				"/api/callbacks/mpesa",
				connectionId,
				"timeout-1",
				"11.00",
				"inflow",
				"2027-01-01T08:00:00Z"
			)
			.andExpect(status().isUnprocessableEntity())
			.andExpect(jsonPath("$.type").value("provider-stale"));

		String status = jdbcTemplate.queryForObject(
			"""
			SELECT status
			FROM provider_connection
			WHERE id = ?
			""",
			String.class,
			UUID.fromString(connectionId)
		);
		Integer count = jdbcTemplate.queryForObject(
			"""
			SELECT COUNT(*)
			FROM "transaction"
			WHERE provider_connection_id = ?
			""",
			Integer.class,
			UUID.fromString(connectionId)
		);
		assertEquals("Stale", status);
		assertEquals(0, count);
	}

}
