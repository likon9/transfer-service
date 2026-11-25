package pet.alexander.transfer_service.dto.request;

import pet.alexander.transfer_service.data.constant.Currency;

import java.math.BigDecimal;
import java.util.UUID;

public record OperationRequestDto(UUID transferId, BigDecimal amount, Currency currency, String description) {}

