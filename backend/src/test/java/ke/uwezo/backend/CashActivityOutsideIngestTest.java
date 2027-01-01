package ke.uwezo.backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import ke.uwezo.backend.ingest.ProviderCallbackPort;

@SpringBootTest(properties = "uwezo.sandbox.secret=test-only-secret")
@AutoConfigureMockMvc
class CashActivityOutsideIngestTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private List<ProviderCallbackPort> adapters;

	@Test
	void cashActivityHasNoIngestAdapterOrRoute() throws Exception {
		assertTrue(adapters.stream().noneMatch(adapter -> adapter.supports("CASH")));
		assertEquals(3, adapters.size());

		mockMvc.perform(post("/api/callbacks/cash")
				.secure(true)
				.header("X-Sandbox-Secret", IngestApiSupport.TEST_SECRET)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{}"))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.type").value("csrf"));
	}

}
