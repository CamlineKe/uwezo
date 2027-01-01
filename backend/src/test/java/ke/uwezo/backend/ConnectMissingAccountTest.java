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

@SpringBootTest
@AutoConfigureMockMvc
class ConnectMissingAccountTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void missingAccountStopsConnect() throws Exception {
		ConnectApiSupport.Session session = ConnectApiSupport.register(
			mockMvc,
			ConnectApiSupport.uniqueEmail("missing-account")
		);
		String businessId = ConnectApiSupport.createBusiness(mockMvc, session, "Missing Account Shop");

		mockMvc.perform(post("/api/businesses/" + businessId + "/connections")
				.secure(true)
				.session(session.httpSession())
				.cookie(session.csrfCookie())
				.header("X-CSRF-TOKEN", session.csrfToken())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"providerCode\":\"MPESA\",\"accountRef\":\"missing-account\"}"))
			.andExpect(status().isUnprocessableEntity())
			.andExpect(jsonPath("$.type").value("connect-blocked"))
			.andExpect(jsonPath("$.errors[0].field").value("accountRef"));
	}

	@Test
	void missingProviderStopsConnect() throws Exception {
		ConnectApiSupport.Session session = ConnectApiSupport.register(
			mockMvc,
			ConnectApiSupport.uniqueEmail("missing-provider")
		);
		String businessId = ConnectApiSupport.createBusiness(mockMvc, session, "Missing Provider Shop");

		mockMvc.perform(post("/api/businesses/" + businessId + "/connections")
				.secure(true)
				.session(session.httpSession())
				.cookie(session.csrfCookie())
				.header("X-CSRF-TOKEN", session.csrfToken())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"providerCode\":\"UNKNOWN\",\"accountRef\":\"254700000001\"}"))
			.andExpect(status().isUnprocessableEntity())
			.andExpect(jsonPath("$.type").value("connect-blocked"))
			.andExpect(jsonPath("$.errors[0].field").value("providerCode"));
	}

}
