package ke.uwezo.backend.ingest;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import ke.uwezo.backend.api.ProblemWriter;
import tools.jackson.databind.ObjectMapper;

@Component
public class SandboxSecretFilter extends OncePerRequestFilter {

	static final String HEADER = "X-Sandbox-Secret";

	private final String expectedSecret;
	private final ObjectMapper objectMapper;

	public SandboxSecretFilter(
			@Value("${uwezo.sandbox.secret:}") String expectedSecret,
			ObjectMapper objectMapper) {
		this.expectedSecret = expectedSecret;
		this.objectMapper = objectMapper;
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		String path = request.getRequestURI();
		return !"/api/callbacks/mpesa".equals(path) && !"/api/callbacks/bank".equals(path);
	}

	@Override
	protected void doFilterInternal(
			HttpServletRequest request,
			HttpServletResponse response,
			FilterChain filterChain) throws ServletException, IOException {
		String provided = request.getHeader(HEADER);
		if (!secretMatches(provided)) {
			ProblemWriter.write(
				response,
				objectMapper,
				401,
				"unauthenticated",
				"Unauthenticated",
				"Sandbox secret is missing or invalid",
				request.getRequestURI()
			);
			return;
		}
		filterChain.doFilter(request, response);
	}

	private boolean secretMatches(String provided) {
		if (expectedSecret == null || expectedSecret.isBlank() || provided == null) {
			return false;
		}
		byte[] expected = expectedSecret.getBytes(StandardCharsets.UTF_8);
		byte[] actual = provided.getBytes(StandardCharsets.UTF_8);
		return MessageDigest.isEqual(expected, actual);
	}

}
