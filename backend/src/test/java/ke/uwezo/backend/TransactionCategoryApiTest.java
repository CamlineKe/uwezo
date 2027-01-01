package ke.uwezo.backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(properties = "uwezo.sandbox.secret=test-only-secret")
@AutoConfigureMockMvc
class TransactionCategoryApiTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Test
	void ownerCanSetChangeAndClearCategoryWithoutChangingIngestedFields() throws Exception {
		ConnectApiSupport.Session session = ConnectApiSupport.register(
			mockMvc,
			ConnectApiSupport.uniqueEmail("tx-cat")
		);
		String businessId = ConnectApiSupport.createBusiness(mockMvc, session, "Category Shop");
		String connectionId = ConnectApiSupport.connect(mockMvc, session, businessId, "MPESA", "254700000001");
		MvcResult ingest = IngestApiSupport.postCallback(
				mockMvc,
				"/api/callbacks/mpesa",
				connectionId,
				"cat-1",
				"18.00",
				"inflow",
				"2027-01-01T08:00:00Z"
			)
			.andExpect(status().isCreated())
			.andReturn();
		String transactionId = jsonField(ingest.getResponse().getContentAsString(), "id");
		String salesId = categoryId(session, businessId, "Sales");
		String otherId = categoryId(session, businessId, "Other");

		mockMvc.perform(patch("/api/transactions/" + transactionId + "/category")
				.secure(true)
				.session(session.httpSession())
				.cookie(session.csrfCookie())
				.header("X-CSRF-TOKEN", session.csrfToken())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"categoryId\":\"" + salesId + "\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.categoryName").value("Sales"))
			.andExpect(jsonPath("$.amount").value("18.0000"))
			.andExpect(jsonPath("$.direction").value("inflow"));

		mockMvc.perform(patch("/api/transactions/" + transactionId + "/category")
				.secure(true)
				.session(session.httpSession())
				.cookie(session.csrfCookie())
				.header("X-CSRF-TOKEN", session.csrfToken())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"categoryId\":\"" + otherId + "\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.categoryName").value("Other"));

		mockMvc.perform(patch("/api/transactions/" + transactionId + "/category")
				.secure(true)
				.session(session.httpSession())
				.cookie(session.csrfCookie())
				.header("X-CSRF-TOKEN", session.csrfToken())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"categoryId\":null}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.categoryId").value((Object) null));

		BigDecimal amount = jdbcTemplate.queryForObject(
			"""
			SELECT amount
			FROM "transaction"
			WHERE id = ?
			""",
			BigDecimal.class,
			UUID.fromString(transactionId)
		);
		assertEquals(0, new BigDecimal("18.00").compareTo(amount));
	}

	private String categoryId(ConnectApiSupport.Session session, String businessId, String name) throws Exception {
		MvcResult result = mockMvc.perform(get("/api/businesses/" + businessId + "/categories")
				.secure(true)
				.session(session.httpSession()))
			.andExpect(status().isOk())
			.andReturn();
		String body = result.getResponse().getContentAsString();
		String marker = "\"name\":\"" + name + "\"";
		int nameAt = body.indexOf(marker);
		if (nameAt < 0) {
			throw new IllegalStateException("Missing Category " + name);
		}
		int idAt = body.lastIndexOf("\"id\":\"", nameAt) + 6;
		return body.substring(idAt, body.indexOf('"', idAt));
	}

	private static String jsonField(String body, String field) {
		String marker = "\"" + field + "\":\"";
		int start = body.indexOf(marker) + marker.length();
		return body.substring(start, body.indexOf('"', start));
	}

}
