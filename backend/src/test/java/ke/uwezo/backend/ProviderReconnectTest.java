package ke.uwezo.backend;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ProviderReconnectTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void reconnectCreatesNewConnection() throws Exception {
		ConnectApiSupport.Session session = ConnectApiSupport.register(
			mockMvc,
			ConnectApiSupport.uniqueEmail("reconnect")
		);
		String businessId = ConnectApiSupport.createBusiness(mockMvc, session, "Reconnect Shop");
		String firstId = ConnectApiSupport.connect(mockMvc, session, businessId, "MPESA", "254700000001");

		mockMvc.perform(post("/api/connections/" + firstId + "/disconnect")
				.secure(true)
				.session(session.httpSession())
				.cookie(session.csrfCookie())
				.header("X-CSRF-TOKEN", session.csrfToken()))
			.andExpect(status().isOk());

		String secondId = ConnectApiSupport.connect(mockMvc, session, businessId, "MPESA", "254700000001");

		mockMvc.perform(get("/api/businesses/" + businessId + "/connections")
				.secure(true)
				.session(session.httpSession()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.length()").value(2))
			.andExpect(jsonPath("$[?(@.id=='" + firstId + "')].status").value("Disconnected"))
			.andExpect(jsonPath("$[?(@.id=='" + secondId + "')].status").value("Connected"));
	}

}
