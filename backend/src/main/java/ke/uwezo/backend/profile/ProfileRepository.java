package ke.uwezo.backend.profile;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import ke.uwezo.backend.overview.CashFlowCalculator;
import ke.uwezo.backend.overview.Indicator;
import ke.uwezo.backend.overview.IndicatorCalculator;
import ke.uwezo.backend.overview.OverviewService.CashFlowView;

@Repository
public class ProfileRepository {

	public record SnapshotInsert(
			UUID id,
			UUID businessId,
			String businessName,
			String period,
			int transactionCount,
			BigDecimal inflows,
			BigDecimal outflows,
			BigDecimal net,
			BigDecimal liquidity,
			BigDecimal stability,
			BigDecimal revenueConsistency,
			BigDecimal expenseSustainability,
			BigDecimal debtBurden,
			String status,
			Instant generatedAt) {
	}

	private final JdbcTemplate jdbcTemplate;

	public ProfileRepository(JdbcTemplate jdbcTemplate) {
		this.jdbcTemplate = jdbcTemplate;
	}

	public ReadinessProfileRecord insert(SnapshotInsert snapshot) {
		jdbcTemplate.update(
			"""
			INSERT INTO financing_readiness_profile (
			    id, business_id, business_name, period, transaction_count,
			    inflows, outflows, net,
			    liquidity, stability, revenue_consistency, expense_sustainability, debt_burden,
			    status, generated_at
			)
			VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
			""",
			snapshot.id(),
			snapshot.businessId(),
			snapshot.businessName(),
			snapshot.period(),
			snapshot.transactionCount(),
			snapshot.inflows(),
			snapshot.outflows(),
			snapshot.net(),
			snapshot.liquidity(),
			snapshot.stability(),
			snapshot.revenueConsistency(),
			snapshot.expenseSustainability(),
			snapshot.debtBurden(),
			snapshot.status(),
			OffsetDateTime.ofInstant(snapshot.generatedAt(), ZoneOffset.UTC)
		);
		return toRecord(
			snapshot.id(),
			snapshot.businessId(),
			snapshot.businessName(),
			snapshot.period(),
			snapshot.transactionCount(),
			snapshot.inflows(),
			snapshot.outflows(),
			snapshot.net(),
			snapshot.liquidity(),
			snapshot.stability(),
			snapshot.revenueConsistency(),
			snapshot.expenseSustainability(),
			snapshot.debtBurden(),
			snapshot.status(),
			snapshot.generatedAt()
		);
	}

	public List<ReadinessProfileRecord> findByBusinessId(UUID businessId) {
		return jdbcTemplate.query(
			"""
			SELECT id, business_id, business_name, period, transaction_count,
			       inflows, outflows, net,
			       liquidity, stability, revenue_consistency, expense_sustainability, debt_burden,
			       status, generated_at
			FROM financing_readiness_profile
			WHERE business_id = ?
			ORDER BY generated_at DESC, id DESC
			""",
			ProfileRepository::mapRow,
			businessId
		);
	}

	public Optional<ReadinessProfileRecord> findByIdAndOwnerId(UUID profileId, UUID ownerId) {
		return jdbcTemplate.query(
			"""
			SELECT p.id, p.business_id, p.business_name, p.period, p.transaction_count,
			       p.inflows, p.outflows, p.net,
			       p.liquidity, p.stability, p.revenue_consistency, p.expense_sustainability, p.debt_burden,
			       p.status, p.generated_at
			FROM financing_readiness_profile p
			JOIN business b ON b.id = p.business_id
			WHERE p.id = ?
			  AND b.owner_id = ?
			""",
			ProfileRepository::mapRow,
			profileId,
			ownerId
		).stream().findFirst();
	}

	public static ReadinessProfileRecord mapRow(ResultSet rs, int rowNum) throws SQLException {
		return toRecord(
			rs.getObject("id", UUID.class),
			rs.getObject("business_id", UUID.class),
			rs.getString("business_name"),
			rs.getString("period"),
			rs.getInt("transaction_count"),
			rs.getBigDecimal("inflows"),
			rs.getBigDecimal("outflows"),
			rs.getBigDecimal("net"),
			rs.getBigDecimal("liquidity"),
			rs.getBigDecimal("stability"),
			rs.getBigDecimal("revenue_consistency"),
			rs.getBigDecimal("expense_sustainability"),
			rs.getBigDecimal("debt_burden"),
			rs.getString("status"),
			rs.getObject("generated_at", OffsetDateTime.class).toInstant()
		);
	}

	private static ReadinessProfileRecord toRecord(
			UUID id,
			UUID businessId,
			String businessName,
			String period,
			int transactionCount,
			BigDecimal inflows,
			BigDecimal outflows,
			BigDecimal net,
			BigDecimal liquidity,
			BigDecimal stability,
			BigDecimal revenueConsistency,
			BigDecimal expenseSustainability,
			BigDecimal debtBurden,
			String status,
			Instant generatedAt) {
		CashFlowView cashFlow = new CashFlowView(
			period,
			CashFlowCalculator.money(inflows),
			CashFlowCalculator.money(outflows),
			CashFlowCalculator.money(net)
		);
		List<Indicator> indicators = List.of(
			new Indicator("Liquidity", formatMoneyOrMissing(liquidity)),
			new Indicator("Stability", formatRatioOrMissing(stability)),
			new Indicator("Revenue consistency", formatRatioOrMissing(revenueConsistency)),
			new Indicator("Expense sustainability", formatRatioOrMissing(expenseSustainability)),
			new Indicator("Debt burden", formatRatioOrMissing(debtBurden))
		);
		return new ReadinessProfileRecord(
			id,
			businessId,
			businessName,
			period,
			transactionCount,
			status,
			cashFlow,
			indicators,
			generatedAt
		);
	}

	private static String formatMoneyOrMissing(BigDecimal value) {
		if (value == null) {
			return IndicatorCalculator.MISSING;
		}
		return CashFlowCalculator.money(value);
	}

	private static String formatRatioOrMissing(BigDecimal value) {
		if (value == null) {
			return IndicatorCalculator.MISSING;
		}
		return value.setScale(4, RoundingMode.HALF_UP).toPlainString();
	}

}
