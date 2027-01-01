package ke.uwezo.backend;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ConnectProviderTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void ownerCanConnectAndListProvider() throws Exception {
		ConnectApiSupport.Session session = ConnectApiSupport.register(
			mockMvc,
			ConnectApiSupport.uniqueEmail("connect")
		);
		String businessId = ConnectApiSupport.createBusiness(mockMvc, session, "Connect Shop");
		ConnectApiSupport.connect(mockMvc, session, businessId, "MPESA", "254700000001");

		mockMvc.perform(get("/api/businesses/" + businessId + "/connections")
				.secure(true)
				.session(session.httpSession()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$[0].providerCode").value("MPESA"))
			.andExpect(jsonPath("$[0].accountRef").value("254700000001"))
			.andExpect(jsonPath("$[0].status").value("Connected"));
	}

	@Test
	void otherOwnerCannotListConnections() throws Exception {
		ConnectApiSupport.Session ownerA = ConnectApiSupport.register(
			mockMvc,
			ConnectApiSupport.uniqueEmail("owner-a")
		);
		ConnectApiSupport.Session ownerB = ConnectApiSupport.register(
			mockMvc,
			ConnectApiSupport.uniqueEmail("owner-b")
		);
		String businessId = ConnectApiSupport.createBusiness(mockMvc, ownerA, "Owner A Shop");
		ConnectApiSupport.connect(mockMvc, ownerA, businessId, "MPESA", "254700000001");

		mockMvc.perform(get("/api/businesses/" + businessId + "/connections")
				.secure(true)
				.session(ownerB.httpSession()))
			.andExpect(status().isNotFound());
	}

}
