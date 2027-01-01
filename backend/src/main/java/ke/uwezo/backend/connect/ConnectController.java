package ke.uwezo.backend.connect;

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
import ke.uwezo.backend.connect.ConnectRepository.ConnectionRecord;

@RestController
public class ConnectController {

	private final ConnectService connectService;

	public ConnectController(ConnectService connectService) {
		this.connectService = connectService;
	}

	@GetMapping("/api/businesses/{businessId}/connections")
	List<ConnectionResponse> list(@PathVariable UUID businessId) {
		return connectService.list(businessId).stream().map(ConnectController::toResponse).toList();
	}

	@PostMapping("/api/businesses/{businessId}/connections")
	@ResponseStatus(HttpStatus.CREATED)
	ConnectionResponse connect(@PathVariable UUID businessId, @Valid @RequestBody ConnectWrite body) {
		return toResponse(connectService.connect(businessId, body.providerCode(), body.accountRef()));
	}

	@PostMapping("/api/connections/{connectionId}/disconnect")
	ConnectionResponse disconnect(@PathVariable UUID connectionId) {
		return toResponse(connectService.disconnect(connectionId));
	}

	private static ConnectionResponse toResponse(ConnectionRecord record) {
		return new ConnectionResponse(
			record.id().toString(),
			record.businessId().toString(),
			record.providerCode(),
			record.accountRef(),
			record.status()
		);
	}

	public record ConnectWrite(@NotBlank String providerCode, @NotBlank String accountRef) {
	}

	public record ConnectionResponse(
			String id,
			String businessId,
			String providerCode,
			String accountRef,
			String status) {
	}

}
