package ke.uwezo.backend;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "uwezo.sandbox.secret=test-only-secret")
@AutoConfigureMockMvc
class TransactionListTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void ownerSeesUncategorizedTransactions() throws Exception {
		ConnectApiSupport.Session session = ConnectApiSupport.register(
			mockMvc,
			ConnectApiSupport.uniqueEmail("tx-list")
		);
		String businessId = ConnectApiSupport.createBusiness(mockMvc, session, "List Shop");
		String connectionId = ConnectApiSupport.connect(mockMvc, session, businessId, "MPESA", "254700000001");
		IngestApiSupport.postCallback(
				mockMvc,
				"/api/callbacks/mpesa",
				connectionId,
				"list-1",
				"12.00",
				"inflow",
				"2027-01-01T08:00:00Z"
			)
			.andExpect(status().isCreated());

		mockMvc.perform(get("/api/businesses/" + businessId + "/transactions")
				.secure(true)
				.session(session.httpSession()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.length()").value(1))
			.andExpect(jsonPath("$[0].callbackReference").value("list-1"))
			.andExpect(jsonPath("$[0].categoryId").value((Object) null))
			.andExpect(jsonPath("$[0].categoryName").value((Object) null));
	}

	@Test
	void limitCapsTheTransactionList() throws Exception {
		ConnectApiSupport.Session session = ConnectApiSupport.register(
			mockMvc,
			ConnectApiSupport.uniqueEmail("tx-limit")
		);
		String businessId = ConnectApiSupport.createBusiness(mockMvc, session, "Limit Shop");
		String connectionId = ConnectApiSupport.connect(mockMvc, session, businessId, "MPESA", "254700000001");
		IngestApiSupport.postCallback(
				mockMvc, "/api/callbacks/mpesa", connectionId, "limit-1", "10.00", "inflow", "2027-01-01T08:00:00Z"
			)
			.andExpect(status().isCreated());
		IngestApiSupport.postCallback(
				mockMvc, "/api/callbacks/mpesa", connectionId, "limit-2", "11.00", "inflow", "2027-01-01T09:00:00Z"
			)
			.andExpect(status().isCreated());

		mockMvc.perform(get("/api/businesses/" + businessId + "/transactions")
				.secure(true)
				.session(session.httpSession())
				.param("limit", "1"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.length()").value(1))
			.andExpect(jsonPath("$[0].callbackReference").value("limit-2"));
	}

	@Test
	void otherOwnerCannotListTransactions() throws Exception {
		ConnectApiSupport.Session ownerA = ConnectApiSupport.register(
			mockMvc,
			ConnectApiSupport.uniqueEmail("tx-a")
		);
		ConnectApiSupport.Session ownerB = ConnectApiSupport.register(
			mockMvc,
			ConnectApiSupport.uniqueEmail("tx-b")
		);
		String businessId = ConnectApiSupport.createBusiness(mockMvc, ownerA, "Owner A List");

		mockMvc.perform(get("/api/businesses/" + businessId + "/transactions")
				.secure(true)
				.session(ownerB.httpSession()))
			.andExpect(status().isNotFound());
	}

	@Test
	void invalidLimitReturnsBadRequest() throws Exception {
		ConnectApiSupport.Session session = ConnectApiSupport.register(
			mockMvc,
			ConnectApiSupport.uniqueEmail("tx-bad-limit")
		);
		String businessId = ConnectApiSupport.createBusiness(mockMvc, session, "Bad Limit Shop");

		mockMvc.perform(get("/api/businesses/" + businessId + "/transactions")
				.secure(true)
				.session(session.httpSession())
				.param("limit", "0"))
			.andExpect(status().isBadRequest());
	}

}
