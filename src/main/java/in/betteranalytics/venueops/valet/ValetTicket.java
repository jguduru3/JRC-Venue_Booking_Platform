package in.betteranalytics.venueops.valet;

import in.betteranalytics.venueops.common.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "valet_tickets")
public class ValetTicket extends TenantScopedEntity {
    public enum Status {
        PARKED, REQUESTED, ASSIGNED, ON_THE_WAY, AT_GATE, DELIVERED;

        public Status next() {
            return switch (this) {
                case ASSIGNED -> ON_THE_WAY;
                case ON_THE_WAY -> AT_GATE;
                case AT_GATE -> DELIVERED;
                default -> throw new IllegalStateException("No automatic next step from " + this);
            };
        }
    }

    @Column(nullable = false)
    private String token;
    @Column(name = "car_description", nullable = false)
    private String carDescription;
    @Column(nullable = false)
    private String plate;
    private String zone;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.PARKED;
    @Column(name = "driver_name")
    private String driverName;
    private String gate;
    @Column(name = "booking_id")
    private UUID bookingId;
    @Column(name = "checked_in_at", nullable = false)
    private Instant checkedInAt;
    @Column(name = "requested_at")
    private Instant requestedAt;
    @Column(name = "delivered_at")
    private Instant deliveredAt;

    protected ValetTicket() {}

    public ValetTicket(String token, String carDescription, String plate, String zone, UUID bookingId, Instant checkedInAt) {
        this.token = token;
        this.carDescription = carDescription;
        this.plate = plate.toUpperCase();
        this.zone = zone;
        this.bookingId = bookingId;
        this.checkedInAt = checkedInAt;
    }

    public String getToken() { return token; }
    public String getCarDescription() { return carDescription; }
    public String getPlate() { return plate; }
    public String getZone() { return zone; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public String getDriverName() { return driverName; }
    public void setDriverName(String driverName) { this.driverName = driverName; }
    public String getGate() { return gate; }
    public void setGate(String gate) { this.gate = gate; }
    public UUID getBookingId() { return bookingId; }
    public Instant getCheckedInAt() { return checkedInAt; }
    public Instant getRequestedAt() { return requestedAt; }
    public void setRequestedAt(Instant requestedAt) { this.requestedAt = requestedAt; }
    public Instant getDeliveredAt() { return deliveredAt; }
    public void setDeliveredAt(Instant deliveredAt) { this.deliveredAt = deliveredAt; }
}
