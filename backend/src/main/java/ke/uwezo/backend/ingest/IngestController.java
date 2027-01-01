package ke.uwezo.backend.ingest;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import ke.uwezo.backend.ingest.IngestRepository.InsertResult;
import ke.uwezo.backend.ingest.IngestRepository.TransactionRow;

@RestController
public class IngestController {

	private final IngestService ingestService;

	public IngestController(IngestService ingestService) {
		this.ingestService = ingestService;
	}

	@PostMapping("/api/callbacks/mpesa")
	ResponseEntity<TransactionResponse> ingestMpesa(@Valid @RequestBody CallbackWrite body) {
		return respond(ingestService.ingest("MPESA", body.toCommand()));
	}

	@PostMapping("/api/callbacks/bank")
	ResponseEntity<TransactionResponse> ingestBank(@Valid @RequestBody CallbackWrite body) {
		return respond(ingestService.ingest("BANK", body.toCommand()));
	}

	private static ResponseEntity<TransactionResponse> respond(InsertResult result) {
		HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
		return ResponseEntity.status(status).body(toResponse(result.transaction()));
	}

	private static TransactionResponse toResponse(TransactionRow row) {
		return new TransactionResponse(
			row.id().toString(),
			row.businessId().toString(),
			row.connectionId().toString(),
			row.amount().toPlainString(),
			row.direction(),
			row.occurredAt().toString(),
			row.callbackReference(),
			row.categoryId() == null ? null : row.categoryId().toString()
		);
	}

	public record CallbackWrite(
			@NotNull UUID connectionId,
			@NotBlank String callbackReference,
			@NotBlank String amount,
			@NotBlank String direction,
			@NotNull OffsetDateTime occurredAt) {

		ProviderCallbackCommand toCommand() {
			return new ProviderCallbackCommand(
				connectionId,
				null,
				callbackReference,
				amount,
				direction,
				occurredAt
			);
		}
	}

	public record TransactionResponse(
			String id,
			String businessId,
			String connectionId,
			String amount,
			String direction,
			String occurredAt,
			String callbackReference,
			String categoryId) {
	}

}
