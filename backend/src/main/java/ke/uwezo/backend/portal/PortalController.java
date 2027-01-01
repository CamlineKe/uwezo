package ke.uwezo.backend.portal;

import java.util.List;
import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import ke.uwezo.backend.consent.ConsentRecord.ConsentedProfileRecord;
import ke.uwezo.backend.consent.ConsentService;

@RestController
public class PortalController {

	private final ConsentService consentService;

	public PortalController(ConsentService consentService) {
		this.consentService = consentService;
	}

	@GetMapping("/api/portal/profiles")
	List<ConsentedProfileRecord> listProfiles() {
		return consentService.listPortalProfiles();
	}

	@GetMapping("/api/portal/profiles/{profileId}")
	ConsentedProfileRecord getProfile(@PathVariable UUID profileId) {
		return consentService.getPortalProfile(profileId);
	}

}
