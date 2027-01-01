package ke.uwezo.backend;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(properties = "uwezo.sandbox.secret=test-only-secret")
@AutoConfigureMockMvc
class DuplicateCallbackTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void duplicateCallbackReturnsExistingTransaction() throws Exception {
		String connectionId = IngestApiSupport.connectedMpesa(mockMvc, "duplicate");
		MvcResult first = IngestApiSupport.postCallback(
				mockMvc,
				"/api/callbacks/mpesa",
				connectionId,
				"dup-1",
				"12.00",
				"inflow",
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
				"dup-1",
				"12.00",
				"inflow",
				"2027-01-01T08:00:00Z"
			)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.id").value(transactionId));
	}

}
