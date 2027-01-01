package ke.uwezo.backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.env.Environment;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class RequestIdHealthTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private Environment environment;

	@Test
	void healthProbeAndApiReadCarryRequestId() throws Exception {
		mockMvc.perform(get("/health"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("up"))
			.andExpect(header().exists(RequestIdFilter.HEADER));

		ConnectApiSupport.Session session = ConnectApiSupport.register(
			mockMvc,
			ConnectApiSupport.uniqueEmail("request-id")
		);
		String businessId = ConnectApiSupport.createBusiness(mockMvc, session, "Request Shop");

		mockMvc.perform(get("/api/businesses/" + businessId + "/dashboard?period=month")
				.secure(true)
				.session(session.httpSession())
				.header(RequestIdFilter.HEADER, "req-nfr-06"))
			.andExpect(status().isOk())
			.andExpect(header().string(RequestIdFilter.HEADER, "req-nfr-06"));
	}

	@Test
	void structuredConsoleLogsUseLogstash() {
		assertEquals("logstash", environment.getProperty("logging.structured.format.console"));
	}

}
