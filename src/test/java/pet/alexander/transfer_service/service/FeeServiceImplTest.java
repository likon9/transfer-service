package pet.alexander.transfer_service.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pet.alexander.transfer_service.data.constant.Currency;
import pet.alexander.transfer_service.dto.request.FeeCalculationRequestDto;
import pet.alexander.transfer_service.dto.response.FeeResponseDto;
import pet.alexander.transfer_service.service.impl.FeeServiceImpl;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FeeServiceImplTest {

    private final FeeServiceImpl feeService = new FeeServiceImpl();

    @ParameterizedTest(name = "amount {0} -> fee {1}")
    @CsvSource({
            "150.00, 0.75",
            "10.00, 0.10",
            "0.01, 0.10",
            "20.00, 0.10",
            "101.00, 0.51",
            "1000.00, 5.00",
            "2000.00, 5.00",
            "5000.00, 5.00"
    })
    void calculate_appliesRateMinimumAndMaximum(String amount, String expectedFee) {
        FeeResponseDto result = feeService.calculate(
                new FeeCalculationRequestDto(new BigDecimal(amount), Currency.BYN));

        assertEquals(0, new BigDecimal(expectedFee).compareTo(result.fee()));
    }

    @Test
    void calculate_returnsAmountCurrencyAndTotal() {
        FeeResponseDto result = feeService.calculate(
                new FeeCalculationRequestDto(new BigDecimal("150.00"), Currency.USD));

        assertEquals(Currency.USD, result.currency());
        assertEquals(0, new BigDecimal("150.00").compareTo(result.amount()));
        assertEquals(0, new BigDecimal("150.75").compareTo(result.total()));
    }
}