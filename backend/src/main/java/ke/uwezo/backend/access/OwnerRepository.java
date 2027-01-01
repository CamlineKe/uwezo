package ke.uwezo.backend.access;

import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class OwnerRepository {

	private final JdbcTemplate jdbcTemplate;

	public OwnerRepository(JdbcTemplate jdbcTemplate) {
		this.jdbcTemplate = jdbcTemplate;
	}

	public OwnerRecord insert(UUID id, String email, String passwordHash) {
		try {
			jdbcTemplate.update(
				"""
				INSERT INTO msme_owner (id, email, password_hash, role)
				VALUES (?, ?, ?, 'MSME_OWNER')
				""",
				id,
				email,
				passwordHash
			);
		} catch (DuplicateKeyException ex) {
			throw new DuplicateEmailException();
		}
		return new OwnerRecord(id, email, passwordHash, "MSME_OWNER");
	}

	public Optional<OwnerRecord> findByEmail(String email) {
		return jdbcTemplate.query(
			"""
			SELECT id, email, password_hash, role
			FROM msme_owner
			WHERE email = ?
			""",
			(rs, rowNum) -> new OwnerRecord(
				rs.getObject("id", UUID.class),
				rs.getString("email"),
				rs.getString("password_hash"),
				rs.getString("role")
			),
			email
		).stream().findFirst();
	}

}
