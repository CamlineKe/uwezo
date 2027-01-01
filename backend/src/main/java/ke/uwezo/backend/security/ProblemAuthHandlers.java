package ke.uwezo.backend.security;

import java.io.IOException;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.csrf.CsrfException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import ke.uwezo.backend.api.ProblemWriter;
import tools.jackson.databind.ObjectMapper;

final class ProblemAuthHandlers {

	private ProblemAuthHandlers() {
	}

	static void unauthenticated(
			HttpServletRequest request,
			HttpServletResponse response,
			ObjectMapper mapper) throws IOException {
		ProblemWriter.write(
			response,
			mapper,
			401,
			"unauthenticated",
			"Unauthenticated",
			"Session is missing or invalid",
			request.getRequestURI()
		);
	}

	static void denied(
			HttpServletRequest request,
			HttpServletResponse response,
			AccessDeniedException exception,
			ObjectMapper mapper) throws IOException {
		if (exception instanceof CsrfException) {
			ProblemWriter.write(
				response,
				mapper,
				403,
				"csrf",
				"CSRF rejected",
				"CSRF token is missing or invalid",
				request.getRequestURI()
			);
			return;
		}
		ProblemWriter.write(
			response,
			mapper,
			403,
			"forbidden",
			"Forbidden",
			"The session owner cannot use this resource",
			request.getRequestURI()
		);
	}

}
