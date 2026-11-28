package in.betteranalytics.venueops.corporate;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface UtilityReadingRepository extends JpaRepository<UtilityReading, UUID> {
    List<UtilityReading> findByBookingId(UUID bookingId);
}
