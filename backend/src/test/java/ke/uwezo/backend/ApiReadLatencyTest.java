package ke.uwezo.backend;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "uwezo.sandbox.secret=test-only-secret")
@AutoConfigureMockMvc
class ApiReadLatencyTest {

	private static final int WARMUP = 3;
	private static final int SAMPLES = 20;
	private static final long P95_LIMIT_MS = 500L;

	@Autowired
	private MockMvc mockMvc;

	@Test
	void dashboardReadP95StaysAtOrUnder500Ms() throws Exception {
		ConnectApiSupport.Session session = ConnectApiSupport.register(
			mockMvc,
			ConnectApiSupport.uniqueEmail("latency")
		);
		String businessId = ConnectApiSupport.createBusiness(mockMvc, session, "Latency Shop");
		String connectionId = ConnectApiSupport.connect(mockMvc, session, businessId, "MPESA", "254700000001");
		IngestApiSupport.postCallback(
				mockMvc,
				"/api/callbacks/mpesa",
				connectionId,
				"lat-1",
				"25.50",
				"inflow",
				"2027-01-01T08:00:00Z"
			)
			.andExpect(status().isCreated());

		String path = "/api/businesses/" + businessId + "/dashboard?period=month";
		for (int i = 0; i < WARMUP; i++) {
			readDashboard(session, path);
		}

		List<Long> samples = new ArrayList<>();
		for (int i = 0; i < SAMPLES; i++) {
			long started = System.nanoTime();
			readDashboard(session, path);
			samples.add((System.nanoTime() - started) / 1_000_000L);
		}

		Collections.sort(samples);
		int index = (int) Math.ceil(0.95 * samples.size()) - 1;
		long p95 = samples.get(Math.max(index, 0));
		assertTrue(p95 <= P95_LIMIT_MS, "p95 API read was " + p95 + " ms");
	}

	private void readDashboard(ConnectApiSupport.Session session, String path) throws Exception {
		mockMvc.perform(get(path).secure(true).session(session.httpSession()))
			.andExpect(status().isOk());
	}

}
