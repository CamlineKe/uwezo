package ke.uwezo.backend.business;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import ke.uwezo.backend.access.AccessService;

@RestController
public class BusinessController {

	private final BusinessRepository businessRepository;
	private final BusinessService businessService;

	public BusinessController(BusinessRepository businessRepository, BusinessService businessService) {
		this.businessRepository = businessRepository;
		this.businessService = businessService;
	}

	@GetMapping("/api/businesses")
	List<BusinessResponse> list() {
		return businessRepository.findByOwnerId(AccessService.currentPrincipal().ownerId()).stream()
			.map(BusinessController::toResponse)
			.toList();
	}

	@PostMapping("/api/businesses")
	@ResponseStatus(HttpStatus.CREATED)
	BusinessResponse create(@Valid @RequestBody BusinessWrite body) {
		BusinessRecord created = businessService.create(
			AccessService.currentPrincipal().ownerId(),
			body.name()
		);
		return toResponse(created);
	}

	private static BusinessResponse toResponse(BusinessRecord record) {
		return new BusinessResponse(record.id().toString(), record.name());
	}

	public record BusinessWrite(@NotBlank String name) {
	}

	public record BusinessResponse(String id, String name) {
	}

}
