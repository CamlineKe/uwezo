package ke.uwezo.backend;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

final class IngestApiSupport {

	static final String TEST_SECRET = "test-only-secret";

	private IngestApiSupport() {
	}

	static ResultActions postCallback(
			MockMvc mockMvc,
			String path,
			String connectionId,
			String callbackReference,
			String amount,
			String direction,
			String occurredAt) throws Exception {
		return mockMvc.perform(post(path)
			.secure(true)
			.header("X-Sandbox-Secret", TEST_SECRET)
			.contentType(MediaType.APPLICATION_JSON)
			.content(body(connectionId, callbackReference, amount, direction, occurredAt)));
	}

	static String body(
			String connectionId,
			String callbackReference,
			String amount,
			String direction,
			String occurredAt) {
		return "{"
			+ "\"connectionId\":\"" + connectionId + "\","
			+ "\"callbackReference\":\"" + callbackReference + "\","
			+ "\"amount\":\"" + amount + "\","
			+ "\"direction\":\"" + direction + "\","
			+ "\"occurredAt\":\"" + occurredAt + "\""
			+ "}";
	}

	static String connectedMpesa(MockMvc mockMvc, String prefix) throws Exception {
		ConnectApiSupport.Session session = ConnectApiSupport.register(
			mockMvc,
			ConnectApiSupport.uniqueEmail(prefix)
		);
		String businessId = ConnectApiSupport.createBusiness(mockMvc, session, prefix + " Shop");
		return ConnectApiSupport.connect(mockMvc, session, businessId, "MPESA", "254700000001");
	}

}
