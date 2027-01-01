package ke.uwezo.backend.transaction;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class TransactionRepository {

	private final JdbcTemplate jdbcTemplate;

	public TransactionRepository(JdbcTemplate jdbcTemplate) {
		this.jdbcTemplate = jdbcTemplate;
	}

	public List<TransactionRecord> findByBusinessId(UUID businessId, int limit) {
		return jdbcTemplate.query(
			"""
			SELECT t.id, t.business_id, t.provider_connection_id, t.amount, t.direction,
			       t.occurred_at, t.callback_reference, t.category_id, c.name AS category_name
			FROM "transaction" t
			LEFT JOIN category c ON c.id = t.category_id
			WHERE t.business_id = ?
			ORDER BY t.occurred_at DESC, t.id DESC
			LIMIT ?
			""",
			(rs, rowNum) -> map(rs),
			businessId,
			limit
		);
	}

	public Optional<OwnedTransaction> findOwnedForUpdate(UUID transactionId, UUID ownerId) {
		List<OwnedTransaction> rows = jdbcTemplate.query(
			"""
			SELECT t.id, t.business_id, t.provider_connection_id, t.amount, t.direction,
			       t.occurred_at, t.callback_reference, t.category_id, NULL AS category_name
			FROM "transaction" t
			JOIN business b ON b.id = t.business_id
			WHERE t.id = ?
			  AND b.owner_id = ?
			FOR UPDATE OF t
			""",
			(rs, rowNum) -> new OwnedTransaction(map(rs)),
			transactionId,
			ownerId
		);
		return rows.stream().findFirst();
	}

	public TransactionRecord updateCategory(TransactionRecord current, UUID categoryId, String categoryName) {
		jdbcTemplate.update(
			"""
			UPDATE "transaction"
			SET category_id = ?
			WHERE id = ?
			""",
			categoryId,
			current.id()
		);
		return new TransactionRecord(
			current.id(),
			current.businessId(),
			current.connectionId(),
			current.amount(),
			current.direction(),
			current.occurredAt(),
			current.callbackReference(),
			categoryId,
			categoryName
		);
	}

	private static TransactionRecord map(java.sql.ResultSet rs) throws java.sql.SQLException {
		return new TransactionRecord(
			rs.getObject("id", UUID.class),
			rs.getObject("business_id", UUID.class),
			rs.getObject("provider_connection_id", UUID.class),
			rs.getBigDecimal("amount"),
			rs.getString("direction"),
			rs.getObject("occurred_at", OffsetDateTime.class),
			rs.getString("callback_reference"),
			rs.getObject("category_id", UUID.class),
			rs.getString("category_name")
		);
	}

	public record TransactionRecord(
			UUID id,
			UUID businessId,
			UUID connectionId,
			BigDecimal amount,
			String direction,
			OffsetDateTime occurredAt,
			String callbackReference,
			UUID categoryId,
			String categoryName) {
	}

	public record OwnedTransaction(TransactionRecord transaction) {
	}

}
