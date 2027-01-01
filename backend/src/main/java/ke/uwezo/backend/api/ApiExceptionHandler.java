package ke.uwezo.backend.api;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import jakarta.servlet.http.HttpServletRequest;
import ke.uwezo.backend.access.DuplicateEmailException;
import ke.uwezo.backend.access.InvalidCredentialsException;
import ke.uwezo.backend.api.ProblemWriter.FieldError;
import ke.uwezo.backend.connect.ConnectBlockedException;
import ke.uwezo.backend.connect.ConnectionNotFoundException;
import ke.uwezo.backend.category.CategoryNotFoundException;
import ke.uwezo.backend.consent.ConsentService.ConsentConflictException;
import ke.uwezo.backend.consent.ConsentService.ConsentRequiredException;
import ke.uwezo.backend.consent.ConsentService.ConsentValidationException;
import ke.uwezo.backend.ingest.IngestBlockedException;
import ke.uwezo.backend.ingest.IngestConnectionNotFoundException;
import ke.uwezo.backend.ingest.InvalidCallbackException;
import ke.uwezo.backend.ingest.ProviderStaleException;
import ke.uwezo.backend.overview.InvalidPeriodException;
import ke.uwezo.backend.overview.PeriodReadNotFoundException;
import ke.uwezo.backend.transaction.CategoryWriteBlockedException;
import ke.uwezo.backend.transaction.InvalidLimitException;
import ke.uwezo.backend.transaction.TransactionNotFoundException;

@RestControllerAdvice
public class ApiExceptionHandler {

	@ExceptionHandler(MethodArgumentNotValidException.class)
	ResponseEntity<ProblemDetail> handleValidation(
			MethodArgumentNotValidException ex,
			HttpServletRequest request) {
		List<FieldError> errors = ex.getBindingResult().getFieldErrors().stream()
			.map(error -> new FieldError(error.getField(), "invalid", error.getDefaultMessage()))
			.toList();
		return problem(HttpStatus.BAD_REQUEST, "validation", "Validation failed", "Request fields are invalid", request, errors);
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	ResponseEntity<ProblemDetail> handleUnreadable(
			HttpMessageNotReadableException ex,
			HttpServletRequest request) {
		return problem(HttpStatus.BAD_REQUEST, "validation", "Validation failed", "Request body is malformed", request, List.of());
	}

	@ExceptionHandler(DuplicateEmailException.class)
	ResponseEntity<ProblemDetail> handleDuplicateEmail(
			DuplicateEmailException ex,
			HttpServletRequest request) {
		return problem(HttpStatus.UNPROCESSABLE_ENTITY, "duplicate-email", "Register blocked", "Email is already registered", request, List.of());
	}

	@ExceptionHandler(InvalidCredentialsException.class)
	ResponseEntity<ProblemDetail> handleInvalidCredentials(
			InvalidCredentialsException ex,
			HttpServletRequest request) {
		return problem(HttpStatus.UNAUTHORIZED, "unauthenticated", "Unauthenticated", "Email or password is invalid", request, List.of());
	}

	@ExceptionHandler(ConnectBlockedException.class)
	ResponseEntity<ProblemDetail> handleConnectBlocked(
			ConnectBlockedException ex,
			HttpServletRequest request) {
		return problem(
			HttpStatus.UNPROCESSABLE_ENTITY,
			"connect-blocked",
			"Connect blocked",
			"Account or Financial provider is missing",
			request,
			ex.errors()
		);
	}

	@ExceptionHandler(ConnectionNotFoundException.class)
	ResponseEntity<ProblemDetail> handleConnectionNotFound(
			ConnectionNotFoundException ex,
			HttpServletRequest request) {
		return problem(HttpStatus.NOT_FOUND, "not-found", "Not found", "The record is missing", request, List.of());
	}

	@ExceptionHandler(CategoryNotFoundException.class)
	ResponseEntity<ProblemDetail> handleCategoryNotFound(
			CategoryNotFoundException ex,
			HttpServletRequest request) {
		return problem(HttpStatus.NOT_FOUND, "not-found", "Not found", "The record is missing", request, List.of());
	}

	@ExceptionHandler(TransactionNotFoundException.class)
	ResponseEntity<ProblemDetail> handleTransactionNotFound(
			TransactionNotFoundException ex,
			HttpServletRequest request) {
		return problem(HttpStatus.NOT_FOUND, "not-found", "Not found", "The record is missing", request, List.of());
	}

	@ExceptionHandler(InvalidLimitException.class)
	ResponseEntity<ProblemDetail> handleInvalidLimit(
			InvalidLimitException ex,
			HttpServletRequest request) {
		return problem(HttpStatus.BAD_REQUEST, "validation", "Validation failed", "Limit must be from 1 to 100", request, List.of());
	}

	@ExceptionHandler(InvalidPeriodException.class)
	ResponseEntity<ProblemDetail> handleInvalidPeriod(
			InvalidPeriodException ex,
			HttpServletRequest request) {
		return problem(HttpStatus.BAD_REQUEST, "validation", "Validation failed", "Period must be day, week, or month", request, List.of());
	}

	@ExceptionHandler(PeriodReadNotFoundException.class)
	ResponseEntity<ProblemDetail> handlePeriodReadNotFound(
			PeriodReadNotFoundException ex,
			HttpServletRequest request) {
		return problem(HttpStatus.NOT_FOUND, "not-found", "Not found", "The record is missing", request, List.of());
	}

	@ExceptionHandler(CategoryWriteBlockedException.class)
	ResponseEntity<ProblemDetail> handleCategoryWriteBlocked(
			CategoryWriteBlockedException ex,
			HttpServletRequest request) {
		return problem(
			HttpStatus.UNPROCESSABLE_ENTITY,
			"category-blocked",
			"Category blocked",
			"Category is missing for this Business",
			request,
			List.of()
		);
	}

	@ExceptionHandler(IngestConnectionNotFoundException.class)
	ResponseEntity<ProblemDetail> handleIngestConnectionNotFound(
			IngestConnectionNotFoundException ex,
			HttpServletRequest request) {
		return problem(HttpStatus.NOT_FOUND, "not-found", "Not found", "The record is missing", request, List.of());
	}

	@ExceptionHandler(InvalidCallbackException.class)
	ResponseEntity<ProblemDetail> handleInvalidCallback(
			InvalidCallbackException ex,
			HttpServletRequest request) {
		return problem(HttpStatus.BAD_REQUEST, "validation", "Validation failed", ex.getMessage(), request, List.of());
	}

	@ExceptionHandler(IngestBlockedException.class)
	ResponseEntity<ProblemDetail> handleIngestBlocked(
			IngestBlockedException ex,
			HttpServletRequest request) {
		return problem(HttpStatus.UNPROCESSABLE_ENTITY, "ingest-blocked", "Ingest blocked", ex.getMessage(), request, List.of());
	}

	@ExceptionHandler(ProviderStaleException.class)
	ResponseEntity<ProblemDetail> handleProviderStale(
			ProviderStaleException ex,
			HttpServletRequest request) {
		return problem(
			HttpStatus.UNPROCESSABLE_ENTITY,
			"provider-stale",
			"Provider stale",
			"The callback wait expired",
			request,
			List.of()
		);
	}

	@ExceptionHandler(ConsentRequiredException.class)
	ResponseEntity<ProblemDetail> handleConsentRequired(
			ConsentRequiredException ex,
			HttpServletRequest request) {
		return problem(
			HttpStatus.FORBIDDEN,
			"consent-required",
			"Consent required",
			ex.getMessage(),
			request,
			List.of()
		);
	}

	@ExceptionHandler(ConsentConflictException.class)
	ResponseEntity<ProblemDetail> handleConsentConflict(
			ConsentConflictException ex,
			HttpServletRequest request) {
		return problem(
			HttpStatus.CONFLICT,
			"consent-conflict",
			"Consent conflict",
			ex.getMessage(),
			request,
			List.of()
		);
	}

	@ExceptionHandler(ConsentValidationException.class)
	ResponseEntity<ProblemDetail> handleConsentValidation(
			ConsentValidationException ex,
			HttpServletRequest request) {
		return problem(
			HttpStatus.BAD_REQUEST,
			"validation",
			"Validation failed",
			ex.getMessage(),
			request,
			ex.errors()
		);
	}

	private static ResponseEntity<ProblemDetail> problem(
			HttpStatus status,
			String type,
			String title,
			String detail,
			HttpServletRequest request,
			List<FieldError> errors) {
		return ResponseEntity.status(status)
			.contentType(MediaType.APPLICATION_PROBLEM_JSON)
			.body(ProblemWriter.problem(status.value(), type, title, detail, request.getRequestURI(), errors));
	}

}
