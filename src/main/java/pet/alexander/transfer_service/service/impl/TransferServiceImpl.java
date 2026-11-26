package pet.alexander.transfer_service.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pet.alexander.transfer_service.client.AccountsClient;
import pet.alexander.transfer_service.data.constant.TransferDirection;
import pet.alexander.transfer_service.data.constant.TransferStatus;
import pet.alexander.transfer_service.data.model.Transfer;
import pet.alexander.transfer_service.data.model.TransferLimit;
import pet.alexander.transfer_service.dto.request.*;
import pet.alexander.transfer_service.dto.response.*;
import pet.alexander.transfer_service.exception.service.*;
import pet.alexander.transfer_service.mapper.TransferMapper;
import pet.alexander.transfer_service.repository.TransferLimitRepository;
import pet.alexander.transfer_service.repository.TransferRepository;
import pet.alexander.transfer_service.service.FeeService;
import pet.alexander.transfer_service.service.TransferService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TransferServiceImpl implements TransferService {

    private static final BigDecimal DEFAULT_PER_TRANSFER_LIMIT = new BigDecimal("5000.00");
    private static final BigDecimal DEFAULT_DAILY_LIMIT = new BigDecimal("10000.00");
    private static final BigDecimal FEE_RATE = new BigDecimal("0.005");
    private static final BigDecimal MIN_FEE = new BigDecimal("0.10");
    private static final BigDecimal MAX_FEE = new BigDecimal("5.00");

    private final TransferRepository transferRepository;
    private final TransferLimitRepository transferLimitRepository;
    private final AccountsClient accountsClient;
    private final TransferMapper transferMapper;
    private final FeeService feeService;

    @Override
    public CreateTransferResult createTransfer(String idempotencyKey, CreateTransferRequestDto request) {

        if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.length() > 64) {
            throw new IllegalArgumentException("Idempotency-Key must be 1-64 characters");
        }

        // 1. идемпотентность
        String requestHash = hash(request);
        Optional<Transfer> existing = transferRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            Transfer transfer = existing.get();
            if (!transfer.getRequestHash().equals(requestHash)) {
                throw new IdempotencyKeyConflictException(idempotencyKey);
            }
            if (transfer.getStatus() == TransferStatus.PENDING || transfer.getStatus() == TransferStatus.DEBITED) {
                throw new RequestInProgressException(idempotencyKey);
            }
            return new CreateTransferResult(transferMapper.toResponse(transfer), false);
        }

        // 2. локальные проверки: без записи в БД, отказ 4xx
        if (request.fromAccountId().equals(request.toAccountId())) {
            throw new SameAccountException(request.fromAccountId());
        }
        checkLimits(request);
        BigDecimal fee = feeService.calculate(
                new FeeCalculationRequestDto(request.amount(), request.currency())).fee();

        // 3. сохраняем перевод в PENDING
        Transfer transfer = Transfer.builder()
                .fromAccountId(request.fromAccountId())
                .toAccountId(request.toAccountId())
                .amount(request.amount())
                .fee(fee)
                .currency(request.currency())
                .status(TransferStatus.PENDING)
                .description(request.description())
                .idempotencyKey(idempotencyKey)
                .requestHash(requestHash)
                .build();
        try {
            transfer = transferRepository.save(transfer);
        } catch (DataIntegrityViolationException e) {
            // параллельный запрос с тем же ключом успел раньше (UNIQUE на idempotency_key)
            throw new RequestInProgressException(idempotencyKey);
        }

        // 4. списание у отправителя: сумма + комиссия
        try {
            accountsClient.debit(transfer.getFromAccountId(), new OperationRequestDto(
                    transfer.getTransferId(), request.amount().add(fee),
                    request.currency(), request.description()));
        } catch (AccountsRejectedException e) {
            return failed(transfer, e.getCode(), e.getMessage());
        } catch (AccountsUnavailableException e) {
            return failed(transfer, "ACCOUNTS_UNAVAILABLE", e.getMessage());
        }
        transfer.setStatus(TransferStatus.DEBITED);
        transfer = transferRepository.save(transfer);

        // 5. зачисление получателю
        try {
            accountsClient.credit(transfer.getToAccountId(), new OperationRequestDto(
                    transfer.getTransferId(), request.amount(),
                    request.currency(), request.description()));
        } catch (AccountsRejectedException | AccountsUnavailableException e) {
            String code = e instanceof AccountsRejectedException r ? r.getCode() : "ACCOUNTS_UNAVAILABLE";
            return compensate(transfer, code, e.getMessage());
        }

        transfer.setStatus(TransferStatus.COMPLETED);
        transfer = transferRepository.save(transfer);
        return new CreateTransferResult(transferMapper.toResponse(transfer), true);
    }

    @Override
    @Transactional(readOnly = true)
    public TransferResponseDto getTransfer(UUID transferId) {
       Transfer transfer = transferRepository.findById(transferId)
               .orElseThrow(() -> new TransferNotFoundException(transferId));
        return transferMapper.toResponse(transfer);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponseDto<TransferResponseDto> getTransfers(TransferFilterDto filter, Pageable pageable) {

        if (filter.from() != null && filter.to() != null && filter.from().isAfter(filter.to())) {
            throw new IllegalArgumentException("from must not be after to");
        }

        Instant from = filter.from() != null ? filter.from() : Instant.EPOCH;
        Instant to = filter.to() != null ? filter.to() : Instant.parse("2999-12-31T00:00:00Z");

        Page<Transfer> result = transferRepository.findHistory(
                filter.accountId(), filter.status(), from, to, pageable);

        return PageResponseDto.from(result.map(transferMapper::toResponse));
    }

    @Override
    @Transactional
    public TransferResponseDto cancelTransfer(UUID transferId) {

        Transfer transfer = transferRepository.findById(transferId)
                .orElseThrow(() -> new TransferNotFoundException(transferId));

        if (transfer.getStatus() != TransferStatus.PENDING) {
            throw new InvalidTransferStateException(transferId, transfer.getStatus());
        }

        transfer.setStatus(TransferStatus.CANCELLED);

        return transferMapper.toResponse(transfer);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponseDto<TransferResponseDto> getAccountTransfers(
            UUID accountId, AccountTransfersFilterDto filter, Pageable pageable) {

        if (filter.from() != null && filter.to() != null && filter.from().isAfter(filter.to())) {
            throw new IllegalArgumentException("from must not be after to");
        }

        TransferDirection direction = filter.direction() != null ? filter.direction() : TransferDirection.ALL;
        Instant from = filter.from() != null ? filter.from() : Instant.EPOCH;
        Instant to = filter.to() != null ? filter.to() : Instant.parse("2999-12-31T00:00:00Z");

        Page<Transfer> result = transferRepository.findByAccount(
                accountId, direction.name(), filter.status(), from, to, pageable);

        return PageResponseDto.from(result.map(transferMapper::toResponse));
    }

    @Override
    @Transactional(readOnly = true)
    public StatsResponseDto getStats(StatsRequestDto request) {

        LocalDate from = request.from();
        LocalDate to = request.to();

        if (from.isAfter(to)) {
            throw new IllegalArgumentException("from must not be after to");
        }
        if (ChronoUnit.DAYS.between(from, to) + 1 > 92) {
            throw new IllegalArgumentException("period must not exceed 92 days");
        }

        Instant fromTs = from.atStartOfDay().toInstant(ZoneOffset.UTC);
        Instant toTs = to.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);

        List<Object[]> rows = request.accountId() == null
                ? transferRepository.findDailyStats(fromTs, toTs)
                : transferRepository.findDailyStatsByAccount(fromTs, toTs, request.accountId());

        List<DailyStatsDto> items = rows.stream().map(this::toDaily).toList();

        StatsTotalsDto totals = new StatsTotalsDto(
                items.stream().mapToLong(DailyStatsDto::totalCount).sum(),
                items.stream().mapToLong(DailyStatsDto::completedCount).sum(),
                items.stream().mapToLong(DailyStatsDto::failedCount).sum(),
                items.stream().map(DailyStatsDto::completedAmount).reduce(BigDecimal.ZERO, BigDecimal::add),
                items.stream().map(DailyStatsDto::totalFee).reduce(BigDecimal.ZERO, BigDecimal::add));

        return new StatsResponseDto(from, to, items, totals);
    }

    @Override
    public TransferResponseDto retryTransfer(UUID transferId) {

        Transfer transfer = transferRepository.findById(transferId)
                .orElseThrow(() -> new TransferNotFoundException(transferId));

        if (transfer.getStatus() != TransferStatus.FAILED
                || !"ACCOUNTS_UNAVAILABLE".equals(transfer.getFailureCode())) {
            throw new InvalidTransferStateException(transferId, transfer.getStatus());
        }

        // из базы суммы приходят с 4 знаками, а Accounts принимает не больше 2
        BigDecimal amount = transfer.getAmount().setScale(2, RoundingMode.HALF_UP);
        BigDecimal fee = transfer.getFee().setScale(2, RoundingMode.HALF_UP);

        transfer.setStatus(TransferStatus.PENDING);
        transfer.setFailureCode(null);
        transfer.setFailureReason(null);
        transfer = transferRepository.save(transfer);

        // списание: сумма + комиссия
        try {
            accountsClient.debit(transfer.getFromAccountId(), new OperationRequestDto(
                    transfer.getTransferId(), amount.add(fee),
                    transfer.getCurrency(), transfer.getDescription()));
        } catch (AccountsRejectedException e) {
            return failed(transfer, e.getCode(), e.getMessage()).transfer();
        } catch (AccountsUnavailableException e) {
            return failed(transfer, "ACCOUNTS_UNAVAILABLE", e.getMessage()).transfer();
        }
        transfer.setStatus(TransferStatus.DEBITED);
        transfer = transferRepository.save(transfer);

        // зачисление: только сумма
        try {
            accountsClient.credit(transfer.getToAccountId(), new OperationRequestDto(
                    transfer.getTransferId(), amount,
                    transfer.getCurrency(), transfer.getDescription()));
        } catch (AccountsRejectedException | AccountsUnavailableException e) {
            String code = e instanceof AccountsRejectedException r ? r.getCode() : "ACCOUNTS_UNAVAILABLE";
            return compensate(transfer, code, e.getMessage()).transfer();
        }

        transfer.setStatus(TransferStatus.COMPLETED);
        transfer = transferRepository.save(transfer);
        return transferMapper.toResponse(transfer);
    }

    private DailyStatsDto toDaily(Object[] r) {
        return new DailyStatsDto(
                LocalDate.parse((String) r[0]),
                ((Number) r[1]).longValue(),
                ((Number) r[2]).longValue(),
                ((Number) r[3]).longValue(),
                new BigDecimal(r[4].toString()),
                new BigDecimal(r[5].toString()));
    }

    private CreateTransferResult compensate(Transfer transfer, String code, String reason) {
        try {
            accountsClient.reverse(transfer.getFromAccountId(), new ReverseRequestDto(
                    transfer.getTransferId(), "DEBIT", "Credit step failed: " + code));

            String finalCode = "ACCOUNTS_UNAVAILABLE".equals(code) ? "CREDIT_UNAVAILABLE" : code;
            return failed(transfer, finalCode, reason);

        } catch (AccountsRejectedException | AccountsUnavailableException e) {
            transfer.setFailureCode("REVERSAL_FAILED");
            transfer.setFailureReason("Credit failed (" + code + "), reversal failed: " + e.getMessage());
            transfer = transferRepository.save(transfer);
            return new CreateTransferResult(transferMapper.toResponse(transfer), true);
        }
    }

    private CreateTransferResult failed(Transfer transfer, String code, String reason) {
        transfer.setStatus(TransferStatus.FAILED);
        transfer.setFailureCode(code);
        transfer.setFailureReason(reason != null && reason.length() > 255 ? reason.substring(0, 255) : reason);
        transfer = transferRepository.save(transfer);
        return new CreateTransferResult(transferMapper.toResponse(transfer), true);
    }

    private void checkLimits(CreateTransferRequestDto request) {
        TransferLimit limit = transferLimitRepository.findById(request.fromAccountId()).orElse(null);
        BigDecimal perTransfer = limit != null ? limit.getPerTransferLimit() : DEFAULT_PER_TRANSFER_LIMIT;
        BigDecimal daily = limit != null ? limit.getDailyLimit() : DEFAULT_DAILY_LIMIT;

        if (request.amount().compareTo(perTransfer) > 0) {
            throw new PerTransferLimitExceededException(request.fromAccountId());
        }

        Instant startOfDay = LocalDate.now(ZoneOffset.UTC).atStartOfDay().toInstant(ZoneOffset.UTC);
        BigDecimal usedToday = transferRepository.sumAmountSince(
                request.fromAccountId(),
                List.of(TransferStatus.PENDING, TransferStatus.DEBITED, TransferStatus.COMPLETED),
                startOfDay);
        if (usedToday == null) {
            usedToday = BigDecimal.ZERO;
        }
        if (usedToday.add(request.amount()).compareTo(daily) > 0) {
            throw new DailyLimitExceededException(request.fromAccountId());
        }
    }

    // 0.5% от суммы, не меньше 0.10 и не больше 5.00
    private BigDecimal calculateFee(BigDecimal amount) {
        BigDecimal fee = amount.multiply(FEE_RATE).setScale(2, RoundingMode.HALF_UP);
        return fee.max(MIN_FEE).min(MAX_FEE);
    }

    // SHA-256 от значимых полей запроса: нужен, чтобы отличить повтор от другого запроса с тем же ключом
    private String hash(CreateTransferRequestDto r) {
        String raw = r.fromAccountId() + "|" + r.toAccountId() + "|"
                + r.amount().stripTrailingZeros().toPlainString() + "|"
                + r.currency() + "|" + (r.description() == null ? "" : r.description());
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
