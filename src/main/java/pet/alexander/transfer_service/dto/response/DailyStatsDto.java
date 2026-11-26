package pet.alexander.transfer_service.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;

public record DailyStatsDto(
        LocalDate date,
        long totalCount,
        long completedCount,
        long failedCount,
        BigDecimal completedAmount,
        BigDecimal totalFee
) {}
