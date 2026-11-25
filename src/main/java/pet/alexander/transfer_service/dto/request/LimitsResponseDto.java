package pet.alexander.transfer_service.dto.request;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record LimitsResponseDto(
        UUID accountId,
        BigDecimal perTransferLimit,
        BigDecimal dailyLimit,
        BigDecimal usedToday,
        BigDecimal remainingToday,
        Instant resetAt
) {}
