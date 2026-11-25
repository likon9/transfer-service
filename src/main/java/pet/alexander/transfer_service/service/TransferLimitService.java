package pet.alexander.transfer_service.service;

import pet.alexander.transfer_service.dto.request.LimitsResponseDto;
import pet.alexander.transfer_service.dto.request.UpdateLimitsRequestDto;

import java.util.UUID;

public interface TransferLimitService {
    LimitsResponseDto getLimits(UUID accountId);

    LimitsResponseDto updateLimits(UUID accountId, UpdateLimitsRequestDto request);
}
