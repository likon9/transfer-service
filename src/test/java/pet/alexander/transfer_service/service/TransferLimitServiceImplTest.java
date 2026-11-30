package pet.alexander.transfer_service.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pet.alexander.transfer_service.data.constant.TransferStatus;
import pet.alexander.transfer_service.data.model.TransferLimit;
import pet.alexander.transfer_service.dto.request.LimitsResponseDto;
import pet.alexander.transfer_service.dto.request.UpdateLimitsRequestDto;
import pet.alexander.transfer_service.repository.TransferLimitRepository;
import pet.alexander.transfer_service.repository.TransferRepository;
import pet.alexander.transfer_service.service.impl.TransferLimitServiceImpl;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransferLimitServiceImplTest {

    @Mock
    private TransferLimitRepository transferLimitRepository;

    @Mock
    private TransferRepository transferRepository;

    @InjectMocks
    private TransferLimitServiceImpl service;

    private final UUID accountId = UUID.randomUUID();

    private void assertMoney(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual),
                "expected " + expected + " but was " + actual);
    }

    private void givenUsedToday(String used) {
        when(transferRepository.sumAmountSince(eq(accountId), anyCollection(), any(Instant.class)))
                .thenReturn(used == null ? null : new BigDecimal(used));
    }

    private TransferLimit limit(String perTransfer, String daily) {
        return TransferLimit.builder()
                .accountId(accountId)
                .perTransferLimit(new BigDecimal(perTransfer))
                .dailyLimit(new BigDecimal(daily))
                .build();
    }

    @Test
    void getLimits_noRecord_returnsDefaultsAndZeroUsed() {
        when(transferLimitRepository.findById(accountId)).thenReturn(Optional.empty());
        givenUsedToday(null);

        LimitsResponseDto result = service.getLimits(accountId);

        assertEquals(accountId, result.accountId());
        assertMoney("5000.00", result.perTransferLimit());
        assertMoney("10000.00", result.dailyLimit());
        assertMoney("0", result.usedToday());
        assertMoney("10000.00", result.remainingToday());
    }

    @Test
    void getLimits_customLimitAndUsed_calculatesRemaining() {
        when(transferLimitRepository.findById(accountId)).thenReturn(Optional.of(limit("3000.00", "8000.00")));
        givenUsedToday("2150.00");

        LimitsResponseDto result = service.getLimits(accountId);

        assertMoney("3000.00", result.perTransferLimit());
        assertMoney("8000.00", result.dailyLimit());
        assertMoney("2150.00", result.usedToday());
        assertMoney("5850.00", result.remainingToday());
    }

    @Test
    void getLimits_usedMoreThanDaily_remainingIsZeroNotNegative() {
        when(transferLimitRepository.findById(accountId)).thenReturn(Optional.of(limit("1000.00", "2000.00")));
        givenUsedToday("2500.00");

        assertMoney("0", service.getLimits(accountId).remainingToday());
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void getLimits_countsOnlyActiveStatusesSinceStartOfUtcDay() {
        when(transferLimitRepository.findById(accountId)).thenReturn(Optional.empty());
        ArgumentCaptor<Collection> statuses = ArgumentCaptor.forClass(Collection.class);
        ArgumentCaptor<Instant> since = ArgumentCaptor.forClass(Instant.class);

        service.getLimits(accountId);

        verify(transferRepository).sumAmountSince(eq(accountId), statuses.capture(), since.capture());
        assertEquals(
                Set.of(TransferStatus.PENDING, TransferStatus.DEBITED, TransferStatus.COMPLETED),
                new HashSet<>(statuses.getValue()));
        assertEquals(LocalDate.now(ZoneOffset.UTC).atStartOfDay().toInstant(ZoneOffset.UTC), since.getValue());
    }

    @Test
    void getLimits_resetAtIsNextUtcMidnight() {
        when(transferLimitRepository.findById(accountId)).thenReturn(Optional.empty());

        Instant expected = LocalDate.now(ZoneOffset.UTC).plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);

        assertEquals(expected, service.getLimits(accountId).resetAt());
    }

    @Test
    void updateLimits_noRecord_createsRecordAndReturnsNewLimits() {
        AtomicReference<TransferLimit> store = new AtomicReference<>();
        when(transferLimitRepository.findById(accountId))
                .thenAnswer(inv -> Optional.ofNullable(store.get()));
        when(transferLimitRepository.save(any(TransferLimit.class))).thenAnswer(inv -> {
            store.set(inv.getArgument(0));
            return inv.getArgument(0);
        });
        givenUsedToday(null);

        LimitsResponseDto result = service.updateLimits(accountId,
                new UpdateLimitsRequestDto(new BigDecimal("3000.00"), new BigDecimal("8000.00")));

        TransferLimit saved = store.get();
        assertEquals(accountId, saved.getAccountId());
        assertMoney("3000.00", saved.getPerTransferLimit());
        assertMoney("8000.00", saved.getDailyLimit());
        assertMoney("3000.00", result.perTransferLimit());
        assertMoney("8000.00", result.dailyLimit());
    }

    @Test
    void updateLimits_existingRecord_updatesItInsteadOfCreatingNew() {
        TransferLimit existing = limit("5000.00", "10000.00");
        AtomicReference<TransferLimit> store = new AtomicReference<>(existing);
        when(transferLimitRepository.findById(accountId))
                .thenAnswer(inv -> Optional.ofNullable(store.get()));
        when(transferLimitRepository.save(any(TransferLimit.class))).thenAnswer(inv -> {
            store.set(inv.getArgument(0));
            return inv.getArgument(0);
        });
        givenUsedToday("2150.00");

        LimitsResponseDto result = service.updateLimits(accountId,
                new UpdateLimitsRequestDto(new BigDecimal("3000.00"), new BigDecimal("8000.00")));

        assertSame(existing, store.get());
        assertMoney("3000.00", existing.getPerTransferLimit());
        assertMoney("8000.00", existing.getDailyLimit());
        assertMoney("5850.00", result.remainingToday());
    }
}