package pet.alexander.transfer_service.dto.request;

import java.util.UUID;

public record ReverseRequestDto(UUID transferId, String operationType, String reason) {}
