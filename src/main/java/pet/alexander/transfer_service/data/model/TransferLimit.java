package pet.alexander.transfer_service.data.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.*;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "transfer_limits")
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class TransferLimit {

    @Id
    @Column(name = "account_id")
    private UUID accountId;

    @Column(name = "per_transfer_limit", nullable = false, precision = 19, scale = 4)
    private BigDecimal perTransferLimit;

    @Column(name = "daily_limit", nullable = false, precision = 19, scale = 4)
    private BigDecimal dailyLimit;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}