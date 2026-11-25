package pet.alexander.transfer_service.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record UpdateLimitsRequestDto(
        @NotNull @DecimalMin("0.01") @Digits(integer = 15, fraction = 2) BigDecimal perTransferLimit,
        @NotNull @DecimalMin("0.01") @Digits(integer = 15, fraction = 2) BigDecimal dailyLimit
) {

    @JsonIgnore
    @AssertTrue(message = "dailyLimit must be greater than or equal to perTransferLimit")
    public boolean isDailyLimitNotLessThanPerTransferLimit() {
        if (perTransferLimit == null || dailyLimit == null) {
            return true;
        }
        return dailyLimit.compareTo(perTransferLimit) >= 0;
    }
}
