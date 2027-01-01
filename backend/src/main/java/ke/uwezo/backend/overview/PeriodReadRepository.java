package ke.uwezo.backend.overview;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class PeriodReadRepository {

	private final JdbcTemplate jdbcTemplate;

	public PeriodReadRepository(JdbcTemplate jdbcTemplate) {
		this.jdbcTemplate = jdbcTemplate;
	}

	public List<Movement> findMovements(UUID businessId, PeriodWindow window) {
		return jdbcTemplate.query(
			"""
			SELECT amount, direction, occurred_at
			FROM "transaction"
			WHERE business_id = ?
			  AND occurred_at >= ?
			  AND occurred_at < ?
			ORDER BY occurred_at, id
			""",
			(rs, rowNum) -> new Movement(
				rs.getBigDecimal("amount"),
				rs.getString("direction"),
				rs.getObject("occurred_at", OffsetDateTime.class).toInstant()
			),
			businessId,
			OffsetDateTime.ofInstant(window.start(), ZoneOffset.UTC),
			OffsetDateTime.ofInstant(window.end(), ZoneOffset.UTC)
		);
	}

	public List<String> findStaleProviderCodes(UUID businessId) {
		return jdbcTemplate.query(
			"""
			SELECT DISTINCT p.code
			FROM provider_connection c
			JOIN financial_provider p ON p.id = c.provider_id
			WHERE c.business_id = ?
			  AND c.status = 'Stale'
			ORDER BY p.code
			""",
			(rs, rowNum) -> rs.getString("code"),
			businessId
		);
	}

}
