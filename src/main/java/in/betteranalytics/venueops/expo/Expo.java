package in.betteranalytics.venueops.expo;

import in.betteranalytics.venueops.common.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.util.UUID;

/** A trade fair occupying a whole hall; the venue sells stalls to exhibitors. */
@Entity
@Table(name = "expos")
public class Expo extends TenantScopedEntity {
    @Column(nullable = false)
    private String name;
    @Column(name = "hall_id", nullable = false)
    private UUID hallId;
    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;
    @Column(nullable = false)
    private int days;
    @Column(name = "venue_run", nullable = false)
    private boolean venueRun = true;

    protected Expo() {}

    public Expo(String name, UUID hallId, LocalDate startDate, int days, boolean venueRun) {
        this.name = name;
        this.hallId = hallId;
        this.startDate = startDate;
        this.days = days;
        this.venueRun = venueRun;
    }

    public LocalDate endDate() { return startDate.plusDays(days - 1L); }
    public String getName() { return name; }
    public UUID getHallId() { return hallId; }
    public LocalDate getStartDate() { return startDate; }
    public int getDays() { return days; }
    public boolean isVenueRun() { return venueRun; }
}
