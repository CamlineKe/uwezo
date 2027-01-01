package ke.uwezo.backend.access;

import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class InstitutionAccountRepository {

	public record InstitutionAccountRecord(
			UUID id,
			String email,
			String passwordHash,
			UUID institutionId,
			String role) {
	}

	private final JdbcTemplate jdbcTemplate;

	public InstitutionAccountRepository(JdbcTemplate jdbcTemplate) {
		this.jdbcTemplate = jdbcTemplate;
	}

	public Optional<InstitutionAccountRecord> findByEmail(String email) {
		return jdbcTemplate.query(
			"""
			SELECT id, email, password_hash, institution_id, role
			FROM institution_account
			WHERE email = ?
			""",
			(rs, rowNum) -> new InstitutionAccountRecord(
				rs.getObject("id", UUID.class),
				rs.getString("email"),
				rs.getString("password_hash"),
				rs.getObject("institution_id", UUID.class),
				rs.getString("role")
			),
			email
		).stream().findFirst();
	}

	public Optional<UUID> findInstitutionIdByCode(String code) {
		return jdbcTemplate.query(
			"""
			SELECT id
			FROM financial_institution
			WHERE code = ?
			""",
			(rs, rowNum) -> rs.getObject("id", UUID.class),
			code
		).stream().findFirst();
	}

	public void upsertByEmail(UUID id, String email, String passwordHash, UUID institutionId) {
		jdbcTemplate.update(
			"""
			INSERT INTO institution_account (id, email, password_hash, institution_id, role)
			VALUES (?, ?, ?, ?, 'FINANCIAL_INSTITUTION')
			ON CONFLICT (email) DO UPDATE
			SET password_hash = EXCLUDED.password_hash,
			    institution_id = EXCLUDED.institution_id
			""",
			id,
			email,
			passwordHash,
			institutionId
		);
	}

}
