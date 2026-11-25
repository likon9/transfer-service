package pet.alexander.transfer_service.service.impl;

import org.springframework.stereotype.Service;
import pet.alexander.transfer_service.dto.request.FeeCalculationRequestDto;
import pet.alexander.transfer_service.dto.response.FeeResponseDto;
import pet.alexander.transfer_service.service.FeeService;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
public class FeeServiceImpl implements FeeService {

    private static final BigDecimal FEE_RATE = new BigDecimal("0.005");
    private static final BigDecimal MIN_FEE = new BigDecimal("0.10");
    private static final BigDecimal MAX_FEE = new BigDecimal("5.00");

    @Override
    public FeeResponseDto calculate(FeeCalculationRequestDto request) {
        BigDecimal fee = request.amount().multiply(FEE_RATE)
                .setScale(2, RoundingMode.HALF_UP)
                .max(MIN_FEE)
                .min(MAX_FEE);
        return new FeeResponseDto(request.amount(), request.currency(), fee, request.amount().add(fee));
    }
}
