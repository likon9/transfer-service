package pet.alexander.transfer_service.dto.response;

import pet.alexander.transfer_service.data.constant.Currency;

import java.math.BigDecimal;

public record FeeResponseDto(
        BigDecimal amount,
        Currency currency,
        BigDecimal fee,
        BigDecimal total
) {}
