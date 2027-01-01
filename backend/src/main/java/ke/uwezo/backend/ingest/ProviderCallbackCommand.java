package ke.uwezo.backend.ingest;

import java.time.OffsetDateTime;
import java.util.UUID;

public record ProviderCallbackCommand(
		UUID connectionId,
		String providerCode,
		String callbackReference,
		String amount,
		String direction,
		OffsetDateTime occurredAt) {
}
