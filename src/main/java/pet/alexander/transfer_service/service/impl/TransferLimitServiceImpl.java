package pet.alexander.transfer_service.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pet.alexander.transfer_service.data.constant.TransferStatus;
import pet.alexander.transfer_service.data.model.TransferLimit;
import pet.alexander.transfer_service.dto.request.LimitsResponseDto;
import pet.alexander.transfer_service.dto.request.UpdateLimitsRequestDto;
import pet.alexander.transfer_service.repository.TransferLimitRepository;
import pet.alexander.transfer_service.repository.TransferRepository;
import pet.alexander.transfer_service.service.TransferLimitService;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TransferLimitServiceImpl implements TransferLimitService {

    private static final BigDecimal DEFAULT_PER_TRANSFER_LIMIT = new BigDecimal("5000.00");
    private static final BigDecimal DEFAULT_DAILY_LIMIT = new BigDecimal("10000.00");

    private final TransferLimitRepository transferLimitRepository;
    private final TransferRepository transferRepository;

    @Override
    @Transactional(readOnly = true)
    public LimitsResponseDto getLimits(UUID accountId) {

        TransferLimit limit = transferLimitRepository.findById(accountId).orElse(null);
        BigDecimal perTransfer = limit != null ? limit.getPerTransferLimit() : DEFAULT_PER_TRANSFER_LIMIT;
        BigDecimal daily = limit != null ? limit.getDailyLimit() : DEFAULT_DAILY_LIMIT;

        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        Instant startOfDay = today.atStartOfDay().toInstant(ZoneOffset.UTC);
        Instant resetAt = today.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);

        BigDecimal used = transferRepository.sumAmountSince(
                accountId,
                List.of(TransferStatus.PENDING, TransferStatus.DEBITED, TransferStatus.COMPLETED),
                startOfDay);
        if (used == null) {
            used = BigDecimal.ZERO;
        }

        BigDecimal remaining = daily.subtract(used).max(BigDecimal.ZERO);

        return new LimitsResponseDto(accountId, perTransfer, daily, used, remaining, resetAt);
    }

    @Override
    @Transactional
    public LimitsResponseDto updateLimits(UUID accountId, UpdateLimitsRequestDto request) {

        TransferLimit limit = transferLimitRepository.findById(accountId)
                .orElseGet(() -> TransferLimit.builder().accountId(accountId).build());

        limit.setPerTransferLimit(request.perTransferLimit());
        limit.setDailyLimit(request.dailyLimit());
        transferLimitRepository.save(limit);

        return getLimits(accountId);
    }
}
