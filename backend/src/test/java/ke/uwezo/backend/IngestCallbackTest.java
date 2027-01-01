package ke.uwezo.backend;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "uwezo.sandbox.secret=test-only-secret")
@AutoConfigureMockMvc
class IngestCallbackTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void validMpesaCallbackRecordsOneTransaction() throws Exception {
		String connectionId = IngestApiSupport.connectedMpesa(mockMvc, "ingest");

		IngestApiSupport.postCallback(
				mockMvc,
				"/api/callbacks/mpesa",
				connectionId,
				"mpesa-1",
				"25.50",
				"inflow",
				"2027-01-01T08:00:00Z"
			)
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.connectionId").value(connectionId))
			.andExpect(jsonPath("$.callbackReference").value("mpesa-1"))
			.andExpect(jsonPath("$.direction").value("inflow"));
	}

	@Test
	void validBankCallbackRecordsOneTransaction() throws Exception {
		ConnectApiSupport.Session session = ConnectApiSupport.register(
			mockMvc,
			ConnectApiSupport.uniqueEmail("ingest-bank")
		);
		String businessId = ConnectApiSupport.createBusiness(mockMvc, session, "Bank Ingest Shop");
		String connectionId = ConnectApiSupport.connect(mockMvc, session, businessId, "BANK", "0011223344");

		IngestApiSupport.postCallback(
				mockMvc,
				"/api/callbacks/bank",
				connectionId,
				"bank-1",
				"40.00",
				"outflow",
				"2027-01-01T09:00:00Z"
			)
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.callbackReference").value("bank-1"))
			.andExpect(jsonPath("$.direction").value("outflow"));
	}

	@Test
	void missingSandboxSecretRejectsCallback() throws Exception {
		String connectionId = IngestApiSupport.connectedMpesa(mockMvc, "ingest-secret");

		mockMvc.perform(post("/api/callbacks/mpesa")
				.secure(true)
				.contentType(MediaType.APPLICATION_JSON)
				.content(IngestApiSupport.body(
					connectionId,
					"mpesa-secret",
					"10.00",
					"inflow",
					"2027-01-01T08:00:00Z"
				)))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.type").value("unauthenticated"));
	}

}
