package ke.uwezo.backend;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import jakarta.servlet.http.Cookie;

final class ConnectApiSupport {

	private ConnectApiSupport() {
	}

	static Session register(MockMvc mockMvc, String email) throws Exception {
		MvcResult result = mockMvc.perform(post("/api/auth/register")
				.secure(true)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"" + email + "\",\"password\":\"password1\"}"))
			.andExpect(status().isCreated())
			.andReturn();
		MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
		Cookie csrfCookie = result.getResponse().getCookie("XSRF-TOKEN");
		assertNotNull(session);
		assertNotNull(csrfCookie);
		String body = result.getResponse().getContentAsString();
		int start = body.indexOf("\"csrfToken\":\"") + 13;
		String csrfToken = body.substring(start, body.indexOf('"', start));
		return new Session(session, csrfCookie, csrfToken);
	}

	static String createBusiness(MockMvc mockMvc, Session session, String name) throws Exception {
		MvcResult result = mockMvc.perform(post("/api/businesses")
				.secure(true)
				.session(session.httpSession())
				.cookie(session.csrfCookie())
				.header("X-CSRF-TOKEN", session.csrfToken())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"" + name + "\"}"))
			.andExpect(status().isCreated())
			.andReturn();
		String body = result.getResponse().getContentAsString();
		int start = body.indexOf("\"id\":\"") + 6;
		return body.substring(start, body.indexOf('"', start));
	}

	static String connect(
			MockMvc mockMvc,
			Session session,
			String businessId,
			String providerCode,
			String accountRef) throws Exception {
		MvcResult result = mockMvc.perform(post("/api/businesses/" + businessId + "/connections")
				.secure(true)
				.session(session.httpSession())
				.cookie(session.csrfCookie())
				.header("X-CSRF-TOKEN", session.csrfToken())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"providerCode\":\"" + providerCode + "\",\"accountRef\":\"" + accountRef + "\"}"))
			.andExpect(status().isCreated())
			.andReturn();
		String body = result.getResponse().getContentAsString();
		int start = body.indexOf("\"id\":\"") + 6;
		return body.substring(start, body.indexOf('"', start));
	}

	static String uniqueEmail(String prefix) {
		return prefix + "-" + UUID.randomUUID() + "@example.test";
	}

	record Session(MockHttpSession httpSession, Cookie csrfCookie, String csrfToken) {
	}

}
