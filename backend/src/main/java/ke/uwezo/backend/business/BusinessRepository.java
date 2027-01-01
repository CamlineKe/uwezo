package ke.uwezo.backend.business;

import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class BusinessRepository {

	private final JdbcTemplate jdbcTemplate;

	public BusinessRepository(JdbcTemplate jdbcTemplate) {
		this.jdbcTemplate = jdbcTemplate;
	}

	public BusinessRecord insert(UUID id, UUID ownerId, String name) {
		jdbcTemplate.update(
			"""
			INSERT INTO business (id, owner_id, name)
			VALUES (?, ?, ?)
			""",
			id,
			ownerId,
			name
		);
		return new BusinessRecord(id, name);
	}

	public List<BusinessRecord> findByOwnerId(UUID ownerId) {
		return jdbcTemplate.query(
			"""
			SELECT id, name
			FROM business
			WHERE owner_id = ?
			ORDER BY name
			""",
			(rs, rowNum) -> new BusinessRecord(rs.getObject("id", UUID.class), rs.getString("name")),
			ownerId
		);
	}

}
