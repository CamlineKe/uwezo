package ke.uwezo.backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class SchemaMigrationTest {

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Test
	void flywayAppliesS1Migrations() {
		Integer applied = jdbcTemplate.queryForObject(
			"""
			SELECT COUNT(*)
			FROM flyway_schema_history
			WHERE success = TRUE
			  AND version IN ('1', '2', '3')
			""",
			Integer.class
		);
		assertEquals(3, applied);
	}

	@Test
	void uniqueIngestKeyExistsOnTransaction() {
		List<String> definitions = jdbcTemplate.query(
			"""
			SELECT pg_get_constraintdef(c.oid)
			FROM pg_constraint c
			JOIN pg_class t ON t.oid = c.conrelid
			WHERE t.relname = 'transaction'
			  AND c.contype = 'u'
			""",
			(rs, rowNum) -> rs.getString(1)
		);
		assertTrue(
			definitions.stream().anyMatch(definition ->
				definition.contains("provider_connection_id")
					&& definition.contains("callback_reference")
			)
		);
	}

	@Test
	void providerSeedRowsExist() {
		Integer seeded = jdbcTemplate.queryForObject(
			"""
			SELECT COUNT(*)
			FROM financial_provider
			WHERE code IN ('MPESA', 'BANK')
			""",
			Integer.class
		);
		assertEquals(2, seeded);
	}

}
