package ke.uwezo.backend;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class RequestIdTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void healthResponseIncludesRequestId() throws Exception {
		mockMvc.perform(get("/health"))
			.andExpect(status().isOk())
			.andExpect(header().exists(RequestIdFilter.HEADER));
	}

	@Test
	void healthResponseKeepsInboundRequestId() throws Exception {
		mockMvc.perform(get("/health").header(RequestIdFilter.HEADER, "req-123"))
			.andExpect(status().isOk())
			.andExpect(header().string(RequestIdFilter.HEADER, "req-123"));
	}

}
