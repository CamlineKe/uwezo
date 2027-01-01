package ke.uwezo.backend.consent;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import ke.uwezo.backend.consent.ConsentRecord.ConsentGrantRequest;
import ke.uwezo.backend.consent.ConsentRecord.FinancialInstitutionRecord;

@RestController
public class ConsentController {

	private final ConsentService consentService;

	public ConsentController(ConsentService consentService) {
		this.consentService = consentService;
	}

	@GetMapping("/api/institutions")
	List<FinancialInstitutionRecord> listInstitutions() {
		return consentService.listInstitutions();
	}

	@PostMapping("/api/profiles/{profileId}/consents")
	@ResponseStatus(HttpStatus.CREATED)
	ConsentRecord grant(
			@PathVariable UUID profileId,
			@Valid @RequestBody ConsentGrantRequest body) {
		return consentService.grant(profileId, body);
	}

	@GetMapping("/api/businesses/{businessId}/consents")
	List<ConsentRecord> listForBusiness(@PathVariable UUID businessId) {
		return consentService.listForBusiness(businessId);
	}

	@PostMapping("/api/consents/{consentId}/revoke")
	ConsentRecord revoke(@PathVariable UUID consentId) {
		return consentService.revoke(consentId);
	}

}
