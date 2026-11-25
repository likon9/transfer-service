package pet.alexander.transfer_service.service;

import pet.alexander.transfer_service.dto.request.FeeCalculationRequestDto;
import pet.alexander.transfer_service.dto.response.FeeResponseDto;

import java.math.BigDecimal;

public interface FeeService {

    FeeResponseDto calculate(FeeCalculationRequestDto request);
}
