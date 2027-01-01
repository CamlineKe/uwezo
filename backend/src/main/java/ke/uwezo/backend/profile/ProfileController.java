package ke.uwezo.backend.profile;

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
import jakarta.validation.constraints.NotBlank;

@RestController
public class ProfileController {

	public record ProfileGenerateRequest(@NotBlank String period) {
	}

	private final ProfileService profileService;

	public ProfileController(ProfileService profileService) {
		this.profileService = profileService;
	}

	@PostMapping("/api/businesses/{businessId}/profiles")
	@ResponseStatus(HttpStatus.CREATED)
	ReadinessProfileRecord generate(
			@PathVariable UUID businessId,
			@Valid @RequestBody ProfileGenerateRequest body) {
		return profileService.generate(businessId, body.period());
	}

	@GetMapping("/api/businesses/{businessId}/profiles")
	List<ReadinessProfileRecord> list(@PathVariable UUID businessId) {
		return profileService.list(businessId);
	}

	@GetMapping("/api/profiles/{profileId}")
	ReadinessProfileRecord get(@PathVariable UUID profileId) {
		return profileService.get(profileId);
	}

}
