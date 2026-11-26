package pet.alexander.transfer_service.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pet.alexander.transfer_service.data.constant.TransferStatus;
import pet.alexander.transfer_service.data.model.Transfer;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TransferRepository extends JpaRepository<Transfer, UUID> {

    Optional<Transfer> findByIdempotencyKey(String idempotencyKey);

    @Query("""
            select sum(t.amount) from Transfer t
            where t.fromAccountId = :accountId
              and t.status in :statuses
              and t.createdAt >= :since
            """)
    BigDecimal sumAmountSince(@Param("accountId") UUID accountId,
                              @Param("statuses") Collection<TransferStatus> statuses,
                              @Param("since") Instant since);

    @Query("""
        select t from Transfer t
        where (:accountId is null or t.fromAccountId = :accountId or t.toAccountId = :accountId)
          and (:status is null or t.status = :status)
          and t.createdAt >= :from
          and t.createdAt < :to
        """)
    Page<Transfer> findHistory(
            @Param("accountId") UUID accountId,
            @Param("status") TransferStatus status,
            @Param("from") Instant from,
            @Param("to") Instant to,
            Pageable pageable);

    @Query("""
        select t from Transfer t
        where ((:direction = 'IN' and t.toAccountId = :accountId)
            or (:direction = 'OUT' and t.fromAccountId = :accountId)
            or (:direction = 'ALL' and (t.fromAccountId = :accountId or t.toAccountId = :accountId)))
          and (:status is null or t.status = :status)
          and t.createdAt >= :from
          and t.createdAt < :to
        """)
    Page<Transfer> findByAccount(
            @Param("accountId") UUID accountId,
            @Param("direction") String direction,
            @Param("status") TransferStatus status,
            @Param("from") Instant from,
            @Param("to") Instant to,
            Pageable pageable);

    @Query(value = """
        SELECT TO_CHAR(created_at AT TIME ZONE 'UTC', 'YYYY-MM-DD') AS stat_date,
               COUNT(*) AS total_count,
               COUNT(*) FILTER (WHERE status = 'COMPLETED') AS completed_count,
               COUNT(*) FILTER (WHERE status = 'FAILED') AS failed_count,
               COALESCE(SUM(amount) FILTER (WHERE status = 'COMPLETED'), 0) AS completed_amount,
               COALESCE(SUM(fee) FILTER (WHERE status = 'COMPLETED'), 0) AS total_fee
        FROM transfers
        WHERE created_at >= :fromTs AND created_at < :toTs
        GROUP BY stat_date
        ORDER BY stat_date
        """, nativeQuery = true)
    List<Object[]> findDailyStats(@Param("fromTs") Instant fromTs, @Param("toTs") Instant toTs);

    @Query(value = """
        SELECT TO_CHAR(created_at AT TIME ZONE 'UTC', 'YYYY-MM-DD') AS stat_date,
               COUNT(*) AS total_count,
               COUNT(*) FILTER (WHERE status = 'COMPLETED') AS completed_count,
               COUNT(*) FILTER (WHERE status = 'FAILED') AS failed_count,
               COALESCE(SUM(amount) FILTER (WHERE status = 'COMPLETED'), 0) AS completed_amount,
               COALESCE(SUM(fee) FILTER (WHERE status = 'COMPLETED'), 0) AS total_fee
        FROM transfers
        WHERE created_at >= :fromTs AND created_at < :toTs
          AND (from_account_id = :accountId OR to_account_id = :accountId)
        GROUP BY stat_date
        ORDER BY stat_date
        """, nativeQuery = true)
    List<Object[]> findDailyStatsByAccount(@Param("fromTs") Instant fromTs,
                                           @Param("toTs") Instant toTs,
                                           @Param("accountId") UUID accountId);

    List<Transfer> findByStatusAndUpdatedAtBefore(TransferStatus status, Instant before);
}
