package in.betteranalytics.venueops.bookings;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface InstalmentRepository extends JpaRepository<Instalment, UUID> {
    List<Instalment> findByBookingIdOrderBySeqAsc(UUID bookingId);
}
