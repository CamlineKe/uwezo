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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class AuthApiTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void registerAndLoginStartCookieSession() throws Exception {
		String email = "owner-" + UUID.randomUUID() + "@example.test";
		MvcResult registered = mockMvc.perform(post("/api/auth/register")
				.secure(true)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"" + email + "\",\"password\":\"password1\"}"))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.role").value("MSME_OWNER"))
			.andExpect(jsonPath("$.csrfToken").isNotEmpty())
			.andReturn();
		assertNotNull(registered.getRequest().getSession(false));

		MvcResult loggedIn = mockMvc.perform(post("/api/auth/login")
				.secure(true)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"" + email + "\",\"password\":\"password1\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.ownerId").value(ownerId(registered)))
			.andReturn();
		assertNotNull(loggedIn.getRequest().getSession(false));
	}

	@Test
	void missingRegisterFieldReturnsValidationProblem() throws Exception {
		mockMvc.perform(post("/api/auth/register")
				.secure(true)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"owner@example.test\"}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.type").value("validation"))
			.andExpect(jsonPath("$.errors[0].field").value("password"));
	}

	@Test
	void missingSessionReturnsUnauthenticated() throws Exception {
		mockMvc.perform(get("/api/businesses").secure(true))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.type").value("unauthenticated"));
	}

	private static String ownerId(MvcResult result) throws Exception {
		String body = result.getResponse().getContentAsString();
		int start = body.indexOf("\"ownerId\":\"") + 11;
		return body.substring(start, body.indexOf('"', start));
	}

}
