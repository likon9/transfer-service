package pet.alexander.transfer_service.dto.response;

import pet.alexander.transfer_service.data.constant.Currency;
import pet.alexander.transfer_service.data.constant.TransferStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TransferResponseDto(
        UUID transferId,
        UUID fromAccountId,
        UUID toAccountId,
        BigDecimal amount,
        Currency currency,
        BigDecimal fee,
        BigDecimal totalDebited,
        TransferStatus status,
        String failureCode,
        String failureReason,
        String description,
        Instant createdAt,
        Instant updatedAt
) {}
