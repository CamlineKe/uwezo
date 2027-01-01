package ke.uwezo.backend.connect;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ConnectRepository {

	private final JdbcTemplate jdbcTemplate;

	public ConnectRepository(JdbcTemplate jdbcTemplate) {
		this.jdbcTemplate = jdbcTemplate;
	}

	public Optional<UUID> findProviderIdByCode(String code) {
		List<UUID> rows = jdbcTemplate.query(
			"""
			SELECT id
			FROM financial_provider
			WHERE code = ?
			""",
			(rs, rowNum) -> rs.getObject("id", UUID.class),
			code
		);
		return rows.stream().findFirst();
	}

	public Optional<UUID> findAccountId(UUID providerId, String accountRef) {
		List<UUID> rows = jdbcTemplate.query(
			"""
			SELECT id
			FROM account
			WHERE provider_id = ?
			  AND account_ref = ?
			""",
			(rs, rowNum) -> rs.getObject("id", UUID.class),
			providerId,
			accountRef
		);
		return rows.stream().findFirst();
	}

	public ConnectionRecord insert(
			UUID id,
			UUID businessId,
			UUID providerId,
			UUID accountId,
			String providerCode,
			String accountRef) {
		jdbcTemplate.update(
			"""
			INSERT INTO provider_connection (id, business_id, provider_id, account_id, status)
			VALUES (?, ?, ?, ?, 'Connected')
			""",
			id,
			businessId,
			providerId,
			accountId
		);
		return new ConnectionRecord(id, businessId, providerCode, accountRef, "Connected");
	}

	public List<ConnectionRecord> findByBusinessId(UUID businessId) {
		return jdbcTemplate.query(
			"""
			SELECT c.id, c.business_id, p.code, a.account_ref, c.status
			FROM provider_connection c
			JOIN financial_provider p ON p.id = c.provider_id
			JOIN account a ON a.id = c.account_id
			WHERE c.business_id = ?
			ORDER BY p.code, a.account_ref
			""",
			(rs, rowNum) -> new ConnectionRecord(
				rs.getObject("id", UUID.class),
				rs.getObject("business_id", UUID.class),
				rs.getString("code"),
				rs.getString("account_ref"),
				rs.getString("status")
			),
			businessId
		);
	}

	public Optional<OwnedConnection> findOwned(UUID connectionId, UUID ownerId) {
		List<OwnedConnection> rows = jdbcTemplate.query(
			"""
			SELECT c.id, c.business_id, p.code, a.account_ref, c.status
			FROM provider_connection c
			JOIN business b ON b.id = c.business_id
			JOIN financial_provider p ON p.id = c.provider_id
			JOIN account a ON a.id = c.account_id
			WHERE c.id = ?
			  AND b.owner_id = ?
			""",
			(rs, rowNum) -> new OwnedConnection(
				new ConnectionRecord(
					rs.getObject("id", UUID.class),
					rs.getObject("business_id", UUID.class),
					rs.getString("code"),
					rs.getString("account_ref"),
					rs.getString("status")
				)
			),
			connectionId,
			ownerId
		);
		return rows.stream().findFirst();
	}

	public ConnectionRecord markDisconnected(ConnectionRecord current) {
		jdbcTemplate.update(
			"""
			UPDATE provider_connection
			SET status = 'Disconnected'
			WHERE id = ?
			""",
			current.id()
		);
		return new ConnectionRecord(
			current.id(),
			current.businessId(),
			current.providerCode(),
			current.accountRef(),
			"Disconnected"
		);
	}

	public record ConnectionRecord(
			UUID id,
			UUID businessId,
			String providerCode,
			String accountRef,
			String status) {
	}

	public record OwnedConnection(ConnectionRecord connection) {
	}

}
