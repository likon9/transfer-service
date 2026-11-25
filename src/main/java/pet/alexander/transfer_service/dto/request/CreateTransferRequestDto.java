package pet.alexander.transfer_service.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import pet.alexander.transfer_service.data.constant.Currency;

import java.math.BigDecimal;
import java.util.UUID;

public record CreateTransferRequestDto(
        @NotNull UUID fromAccountId,
        @NotNull UUID toAccountId,
        @NotNull @DecimalMin("0.01") @Digits(integer = 15, fraction = 2) BigDecimal amount,
        @NotNull Currency currency,
        @Size(max = 140) String description
) {}
