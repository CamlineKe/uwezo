package ke.uwezo.backend.ingest;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public record TranslatedCallback(
		UUID connectionId,
		String callbackReference,
		BigDecimal amount,
		String direction,
		OffsetDateTime occurredAt) {
}
