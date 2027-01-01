package ke.uwezo.backend.overview;

import java.math.BigDecimal;

public record CashFlowTotals(BigDecimal inflows, BigDecimal outflows, BigDecimal net) {
}
