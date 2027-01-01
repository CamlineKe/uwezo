package ke.uwezo.backend.ingest;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class IngestRepository {

	private final JdbcTemplate jdbcTemplate;

	public IngestRepository(JdbcTemplate jdbcTemplate) {
		this.jdbcTemplate = jdbcTemplate;
	}

	public Optional<ConnectionRow> findConnection(UUID connectionId) {
		List<ConnectionRow> rows = jdbcTemplate.query(
			"""
			SELECT c.id, c.business_id, p.code, c.status
			FROM provider_connection c
			JOIN financial_provider p ON p.id = c.provider_id
			WHERE c.id = ?
			""",
			(rs, rowNum) -> new ConnectionRow(
				rs.getObject("id", UUID.class),
				rs.getObject("business_id", UUID.class),
				rs.getString("code"),
				rs.getString("status")
			),
			connectionId
		);
		return rows.stream().findFirst();
	}

	public void markStale(UUID connectionId) {
		jdbcTemplate.update(
			"""
			UPDATE provider_connection
			SET status = 'Stale'
			WHERE id = ?
			  AND status <> 'Disconnected'
			""",
			connectionId
		);
	}

	public void markConnected(UUID connectionId) {
		jdbcTemplate.update(
			"""
			UPDATE provider_connection
			SET status = 'Connected'
			WHERE id = ?
			  AND status = 'Stale'
			""",
			connectionId
		);
	}

	@Transactional
	public InsertResult insertOrReturn(UUID businessId, TranslatedCallback callback) {
		UUID id = UUID.randomUUID();
		List<TransactionRow> inserted = jdbcTemplate.query(
			"""
			INSERT INTO "transaction" (
				id, business_id, provider_connection_id, amount, direction, occurred_at, callback_reference
			)
			VALUES (?, ?, ?, ?, ?, ?, ?)
			ON CONFLICT (provider_connection_id, callback_reference) DO NOTHING
			RETURNING id, business_id, provider_connection_id, amount, direction, occurred_at, callback_reference, category_id
			""",
			(rs, rowNum) -> mapTransaction(rs),
			id,
			businessId,
			callback.connectionId(),
			callback.amount(),
			callback.direction(),
			callback.occurredAt(),
			callback.callbackReference()
		);
		if (!inserted.isEmpty()) {
			return new InsertResult(inserted.getFirst(), true);
		}
		TransactionRow existing = findByIngestKey(callback.connectionId(), callback.callbackReference())
			.orElseThrow(() -> new IllegalStateException("Duplicate ingest key has no Transaction."));
		return new InsertResult(existing, false);
	}

	public Optional<TransactionRow> findByIngestKey(UUID connectionId, String callbackReference) {
		List<TransactionRow> rows = jdbcTemplate.query(
			"""
			SELECT id, business_id, provider_connection_id, amount, direction, occurred_at, callback_reference, category_id
			FROM "transaction"
			WHERE provider_connection_id = ?
			  AND callback_reference = ?
			""",
			(rs, rowNum) -> mapTransaction(rs),
			connectionId,
			callbackReference
		);
		return rows.stream().findFirst();
	}

	private static TransactionRow mapTransaction(java.sql.ResultSet rs) throws java.sql.SQLException {
		return new TransactionRow(
			rs.getObject("id", UUID.class),
			rs.getObject("business_id", UUID.class),
			rs.getObject("provider_connection_id", UUID.class),
			rs.getBigDecimal("amount"),
			rs.getString("direction"),
			rs.getObject("occurred_at", OffsetDateTime.class),
			rs.getString("callback_reference"),
			rs.getObject("category_id", UUID.class)
		);
	}

	public record ConnectionRow(UUID id, UUID businessId, String providerCode, String status) {
	}

	public record TransactionRow(
			UUID id,
			UUID businessId,
			UUID connectionId,
			BigDecimal amount,
			String direction,
			OffsetDateTime occurredAt,
			String callbackReference,
			UUID categoryId) {
	}

	public record InsertResult(TransactionRow transaction, boolean created) {
	}

}
