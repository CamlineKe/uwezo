package ke.uwezo.backend.category;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class CategoryRepository {

	private final JdbcTemplate jdbcTemplate;

	public CategoryRepository(JdbcTemplate jdbcTemplate) {
		this.jdbcTemplate = jdbcTemplate;
	}

	public void seedDefaults(UUID businessId) {
		for (String name : CategoryNames.DEFAULTS) {
			jdbcTemplate.update(
				"""
				INSERT INTO category (id, business_id, name)
				VALUES (?, ?, ?)
				ON CONFLICT (business_id, name) DO NOTHING
				""",
				UUID.randomUUID(),
				businessId,
				name
			);
		}
	}

	public List<CategoryRecord> findByBusinessId(UUID businessId) {
		return jdbcTemplate.query(
			"""
			SELECT id, business_id, name
			FROM category
			WHERE business_id = ?
			ORDER BY name
			""",
			(rs, rowNum) -> new CategoryRecord(
				rs.getObject("id", UUID.class),
				rs.getObject("business_id", UUID.class),
				rs.getString("name")
			),
			businessId
		);
	}

	public Optional<CategoryRecord> findOwned(UUID categoryId, UUID businessId) {
		List<CategoryRecord> rows = jdbcTemplate.query(
			"""
			SELECT id, business_id, name
			FROM category
			WHERE id = ?
			  AND business_id = ?
			""",
			(rs, rowNum) -> new CategoryRecord(
				rs.getObject("id", UUID.class),
				rs.getObject("business_id", UUID.class),
				rs.getString("name")
			),
			categoryId,
			businessId
		);
		return rows.stream().findFirst();
	}

	public record CategoryRecord(UUID id, UUID businessId, String name) {
	}

}
