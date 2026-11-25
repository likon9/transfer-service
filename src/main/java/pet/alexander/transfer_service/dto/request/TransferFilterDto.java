package pet.alexander.transfer_service.dto.request;

import org.springframework.format.annotation.DateTimeFormat;
import pet.alexander.transfer_service.data.constant.TransferStatus;

import java.time.Instant;
import java.util.UUID;

public record TransferFilterDto(
        UUID accountId,
        TransferStatus status,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to
) {}
