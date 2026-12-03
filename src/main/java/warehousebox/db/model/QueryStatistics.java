package warehousebox.db.model;

import java.math.BigDecimal;

public record QueryStatistics(int countRecords, BigDecimal sumQuantities) {
}
