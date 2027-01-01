package ke.uwezo.backend;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import jakarta.servlet.http.Cookie;

@SpringBootTest
@AutoConfigureMockMvc
class CreateBusinessTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void sessionOwnerCanCreateAndListBusiness() throws Exception {
		Session session = register("owner-" + UUID.randomUUID() + "@example.test");

		mockMvc.perform(post("/api/businesses")
				.secure(true)
				.session(session.httpSession())
				.cookie(session.csrfCookie())
				.header("X-CSRF-TOKEN", session.csrfToken())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"Kiosk One\"}"))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.name").value("Kiosk One"));

		mockMvc.perform(get("/api/businesses").secure(true).session(session.httpSession()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$[0].name").value("Kiosk One"));
	}

	@Test
	void ownerListHidesAnotherOwnerBusiness() throws Exception {
		Session ownerA = register("owner-a-" + UUID.randomUUID() + "@example.test");
		Session ownerB = register("owner-b-" + UUID.randomUUID() + "@example.test");

		mockMvc.perform(post("/api/businesses")
				.secure(true)
				.session(ownerA.httpSession())
				.cookie(ownerA.csrfCookie())
				.header("X-CSRF-TOKEN", ownerA.csrfToken())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"Owner A Shop\"}"))
			.andExpect(status().isCreated());

		mockMvc.perform(get("/api/businesses").secure(true).session(ownerB.httpSession()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$").isEmpty());
	}

	@Test
	void missingCsrfOnCreateReturnsForbidden() throws Exception {
		Session session = register("owner-" + UUID.randomUUID() + "@example.test");

		mockMvc.perform(post("/api/businesses")
				.secure(true)
				.session(session.httpSession())
				.cookie(session.csrfCookie())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"Kiosk One\"}"))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.type").value("csrf"));
	}

	private Session register(String email) throws Exception {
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

	private record Session(MockHttpSession httpSession, Cookie csrfCookie, String csrfToken) {
	}

}
