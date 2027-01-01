package ke.uwezo.backend.transaction;

import java.util.List;
import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import ke.uwezo.backend.transaction.TransactionRepository.TransactionRecord;

@RestController
public class TransactionController {

	private final TransactionService transactionService;

	public TransactionController(TransactionService transactionService) {
		this.transactionService = transactionService;
	}

	@GetMapping("/api/businesses/{businessId}/transactions")
	List<TransactionResponse> list(
			@PathVariable UUID businessId,
			@RequestParam(required = false) Integer limit) {
		return transactionService.list(businessId, limit).stream().map(TransactionController::toResponse).toList();
	}

	@PatchMapping("/api/transactions/{transactionId}/category")
	TransactionResponse setCategory(@PathVariable UUID transactionId, @RequestBody CategoryWrite body) {
		return toResponse(transactionService.setCategory(transactionId, body.categoryId()));
	}

	private static TransactionResponse toResponse(TransactionRecord record) {
		return new TransactionResponse(
			record.id().toString(),
			record.businessId().toString(),
			record.connectionId().toString(),
			record.amount().toPlainString(),
			record.direction(),
			record.occurredAt().toString(),
			record.callbackReference(),
			record.categoryId() == null ? null : record.categoryId().toString(),
			record.categoryName()
		);
	}

	public record CategoryWrite(UUID categoryId) {
	}

	public record TransactionResponse(
			String id,
			String businessId,
			String connectionId,
			String amount,
			String direction,
			String occurredAt,
			String callbackReference,
			String categoryId,
			String categoryName) {
	}

}
