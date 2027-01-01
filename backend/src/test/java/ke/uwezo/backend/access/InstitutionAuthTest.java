package ke.uwezo.backend.access;

import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class InstitutionAuthTest {

	private static final String SANDBOX_BANK_ID = "55555555-5555-5555-5555-555555555555";
	private static final String TEST_EMAIL_PREFIX = "inst-auth-";
	private static final String TEST_PASS_INPUT = "test-only-pass-1";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private InstitutionAccountRepository institutionAccountRepository;

	@Autowired
	private InstitutionAccountSeeder institutionAccountSeeder;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Test
	void institutionLoginStartsRoleSessionAndBlocksOwnerRoutes() throws Exception {
		String email = TEST_EMAIL_PREFIX + UUID.randomUUID() + "@example.test";
		UUID businessId = UUID.randomUUID();
		UUID profileId = UUID.randomUUID();
		institutionAccountRepository.upsertByEmail(
			UUID.randomUUID(),
			email,
			passwordEncoder.encode(TEST_PASS_INPUT),
			UUID.fromString(SANDBOX_BANK_ID)
		);
		try {
			MvcResult login = mockMvc.perform(post("/api/auth/login")
					.secure(true)
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"email\":\"" + email + "\",\"password\":\"" + TEST_PASS_INPUT + "\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.role").value("FINANCIAL_INSTITUTION"))
				.andExpect(jsonPath("$.institutionId").value(SANDBOX_BANK_ID))
				.andExpect(jsonPath("$.ownerId").value(nullValue()))
				.andExpect(jsonPath("$.csrfToken").isNotEmpty())
				.andReturn();

			MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);
			assertNotNull(session);

			mockMvc.perform(get("/api/auth/session")
					.secure(true)
					.session(session))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.role").value("FINANCIAL_INSTITUTION"))
				.andExpect(jsonPath("$.institutionId").value(SANDBOX_BANK_ID))
				.andExpect(jsonPath("$.ownerId").value(nullValue()))
				.andExpect(jsonPath("$.csrfToken").isNotEmpty());

			mockMvc.perform(get("/api/businesses").secure(true).session(session))
				.andExpect(status().isForbidden());
			mockMvc.perform(get("/api/businesses/" + businessId + "/transactions").secure(true).session(session))
				.andExpect(status().isForbidden());
			mockMvc.perform(get("/api/businesses/" + businessId + "/connections").secure(true).session(session))
				.andExpect(status().isForbidden());
			mockMvc.perform(get("/api/businesses/" + businessId + "/dashboard?period=month").secure(true).session(session))
				.andExpect(status().isForbidden());
			mockMvc.perform(get("/api/institutions").secure(true).session(session))
				.andExpect(status().isForbidden());
			mockMvc.perform(get("/api/profiles/" + profileId).secure(true).session(session))
				.andExpect(status().isForbidden());

			mockMvc.perform(post("/api/auth/login")
					.secure(true)
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"email\":\"" + email + "\",\"password\":\"wrong-pass-1\"}"))
				.andExpect(status().isUnauthorized());
		}
		finally {
			jdbcTemplate.update("DELETE FROM institution_account WHERE email = ?", email);
		}
	}

	@Test
	void ownerSessionHasNullInstitutionIdAndIsBlockedFromPortalRoutes() throws Exception {
		String email = "owner-role-" + UUID.randomUUID() + "@example.test";
		try {
			MvcResult registered = mockMvc.perform(post("/api/auth/register")
					.secure(true)
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"email\":\"" + email + "\",\"password\":\"test-only-pass-2\"}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.role").value("MSME_OWNER"))
				.andExpect(jsonPath("$.ownerId").isNotEmpty())
				.andExpect(jsonPath("$.institutionId").value(nullValue()))
				.andReturn();

			MockHttpSession session = (MockHttpSession) registered.getRequest().getSession(false);
			assertNotNull(session);

			mockMvc.perform(get("/api/portal/profiles").secure(true).session(session))
				.andExpect(status().isForbidden());
		}
		finally {
			jdbcTemplate.update("DELETE FROM msme_owner WHERE email = ?", email);
		}
	}

	@Test
	void seederSkipsWhenBlankAndUpsertsWhenConfigured() {
		String email = TEST_EMAIL_PREFIX + "seed-" + UUID.randomUUID() + "@example.test";
		try {
			institutionAccountSeeder.seedIfConfigured("", "", "SANDBOX_BANK");
			assertTrue(institutionAccountRepository.findByEmail(email).isEmpty());

			institutionAccountSeeder.seedIfConfigured(email, TEST_PASS_INPUT, "SANDBOX_BANK");
			var created = institutionAccountRepository.findByEmail(email);
			assertTrue(created.isPresent());
			assertEquals(UUID.fromString(SANDBOX_BANK_ID), created.get().institutionId());
			assertEquals("FINANCIAL_INSTITUTION", created.get().role());
			assertTrue(passwordEncoder.matches(TEST_PASS_INPUT, created.get().passwordHash()));

			institutionAccountSeeder.seedIfConfigured(email, "test-only-rotated-1", "SANDBOX_SACCO");
			var updated = institutionAccountRepository.findByEmail(email);
			assertTrue(updated.isPresent());
			assertEquals(
				UUID.fromString("66666666-6666-6666-6666-666666666666"),
				updated.get().institutionId()
			);
			assertTrue(passwordEncoder.matches("test-only-rotated-1", updated.get().passwordHash()));
		}
		finally {
			jdbcTemplate.update("DELETE FROM institution_account WHERE email = ?", email);
		}
	}

}
