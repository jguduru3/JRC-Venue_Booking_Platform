package in.betteranalytics.venueops.halls;

import in.betteranalytics.venueops.common.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.util.UUID;

/** A hall taken out of sale for maintenance or private use. */
@Entity
@Table(name = "date_blocks")
public class DateBlock extends TenantScopedEntity {
    @Column(name = "hall_id", nullable = false)
    private UUID hallId;
    @Column(name = "block_date", nullable = false)
    private LocalDate blockDate;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Slot slot;
    private String reason;
    @Column(name = "created_by", nullable = false)
    private String createdBy;
    @Column(name = "created_by_sub")
    private String createdBySub;

    protected DateBlock() {}

    public DateBlock(UUID hallId, LocalDate blockDate, Slot slot, String reason, String createdBy, String createdBySub) {
        this.hallId = hallId;
        this.blockDate = blockDate;
        this.slot = slot;
        this.reason = reason;
        this.createdBy = createdBy;
        this.createdBySub = createdBySub;
    }

    public boolean createdBy(String subject) {
        return createdBySub != null && createdBySub.equals(subject);
    }

    public UUID getHallId() { return hallId; }
    public LocalDate getBlockDate() { return blockDate; }
    public Slot getSlot() { return slot; }
    public String getReason() { return reason; }
    public String getCreatedBy() { return createdBy; }
}
