package pet.alexander.transfer_service.dto.request;

import org.springframework.format.annotation.DateTimeFormat;
import pet.alexander.transfer_service.data.constant.TransferDirection;
import pet.alexander.transfer_service.data.constant.TransferStatus;

import java.time.Instant;

public record AccountTransfersFilterDto(
        TransferDirection direction,
        TransferStatus status,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to
) {}
