package pet.alexander.transfer_service.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record OperationResponseDto(UUID accountOperationId, UUID accountId, String type,
                                   BigDecimal amount, BigDecimal balanceAfter, UUID transferId, String description, Instant createdAt) {}