package pet.alexander.transfer_service.dto.response;

import java.math.BigDecimal;

public record StatsTotalsDto(
        long totalCount,
        long completedCount,
        long failedCount,
        BigDecimal completedAmount,
        BigDecimal totalFee
) {}