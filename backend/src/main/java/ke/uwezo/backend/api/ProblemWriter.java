package ke.uwezo.backend.api;

import java.io.IOException;
import java.net.URI;
import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;

import jakarta.servlet.http.HttpServletResponse;
import tools.jackson.databind.ObjectMapper;

public final class ProblemWriter {

	private ProblemWriter() {
	}

	public static ProblemDetail problem(
			int status,
			String type,
			String title,
			String detail,
			String instance,
			List<FieldError> errors) {
		ProblemDetail problem = ProblemDetail.forStatus(status);
		problem.setType(URI.create(type));
		problem.setTitle(title);
		problem.setDetail(detail);
		problem.setInstance(URI.create(instance));
		if (errors != null && !errors.isEmpty()) {
			problem.setProperty("errors", errors);
		}
		return problem;
	}

	public static void write(
			HttpServletResponse response,
			ObjectMapper mapper,
			int status,
			String type,
			String title,
			String detail,
			String instance) throws IOException {
		response.setStatus(status);
		response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		mapper.writeValue(
			response.getOutputStream(),
			problem(status, type, title, detail, instance, List.of())
		);
	}

	public record FieldError(String field, String code, String message) {
	}

}
