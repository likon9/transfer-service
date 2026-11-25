package pet.alexander.transfer_service.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import pet.alexander.transfer_service.data.constant.Currency;

import java.math.BigDecimal;

public record FeeCalculationRequestDto(
        @NotNull @DecimalMin("0.01") @Digits(integer = 15, fraction = 2) BigDecimal amount,
        @NotNull Currency currency
) {}
