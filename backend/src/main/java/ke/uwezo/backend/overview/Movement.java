package ke.uwezo.backend.overview;

import java.math.BigDecimal;
import java.time.Instant;

public record Movement(BigDecimal amount, String direction, Instant occurredAt) {
}
