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
class CategoryCatalogTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void newBusinessHasSixNamedCategories() throws Exception {
		ConnectApiSupport.Session session = ConnectApiSupport.register(
			mockMvc,
			ConnectApiSupport.uniqueEmail("catalog")
		);
		String businessId = ConnectApiSupport.createBusiness(mockMvc, session, "Catalog Shop");

		mockMvc.perform(get("/api/businesses/" + businessId + "/categories")
				.secure(true)
				.session(session.httpSession()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.length()").value(6))
			.andExpect(jsonPath("$[0].name").value("Inventory"))
			.andExpect(jsonPath("$[1].name").value("Other"))
			.andExpect(jsonPath("$[2].name").value("Salaries"))
			.andExpect(jsonPath("$[3].name").value("Sales"))
			.andExpect(jsonPath("$[4].name").value("Transport"))
			.andExpect(jsonPath("$[5].name").value("Utilities"));
	}

	@Test
	void otherOwnerCannotListCategories() throws Exception {
		ConnectApiSupport.Session ownerA = ConnectApiSupport.register(
			mockMvc,
			ConnectApiSupport.uniqueEmail("catalog-a")
		);
		ConnectApiSupport.Session ownerB = ConnectApiSupport.register(
			mockMvc,
			ConnectApiSupport.uniqueEmail("catalog-b")
		);
		String businessId = ConnectApiSupport.createBusiness(mockMvc, ownerA, "Owner A Catalog");

		mockMvc.perform(get("/api/businesses/" + businessId + "/categories")
				.secure(true)
				.session(ownerB.httpSession()))
			.andExpect(status().isNotFound());
	}

}
