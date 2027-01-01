package ke.uwezo.backend.access;

import org.springframework.http.HttpStatus;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import ke.uwezo.backend.access.AuthRequests.LoginRequest;
import ke.uwezo.backend.access.AuthRequests.RegisterRequest;
import ke.uwezo.backend.access.AuthRequests.SessionResponse;

@RestController
public class AccessController {

	private final AccessService accessService;

	public AccessController(AccessService accessService) {
		this.accessService = accessService;
	}

	@PostMapping("/api/auth/register")
	@ResponseStatus(HttpStatus.CREATED)
	SessionResponse register(
			@Valid @RequestBody RegisterRequest body,
			CsrfToken csrfToken,
			HttpServletRequest request,
			HttpServletResponse response) {
		return accessService.register(body.email(), body.password(), csrfToken.getToken(), request, response);
	}

	@PostMapping("/api/auth/login")
	SessionResponse login(
			@Valid @RequestBody LoginRequest body,
			CsrfToken csrfToken,
			HttpServletRequest request,
			HttpServletResponse response) {
		return accessService.login(body.email(), body.password(), csrfToken.getToken(), request, response);
	}

	@PostMapping("/api/auth/logout")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void logout(HttpServletRequest request) {
		accessService.logout(request);
	}

	@GetMapping("/api/auth/session")
	SessionResponse session(CsrfToken csrfToken) {
		return accessService.currentSession(csrfToken.getToken());
	}

}
