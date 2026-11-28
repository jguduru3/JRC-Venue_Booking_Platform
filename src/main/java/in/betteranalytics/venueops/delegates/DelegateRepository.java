package in.betteranalytics.venueops.delegates;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DelegateRepository extends JpaRepository<Delegate, UUID> {
    List<Delegate> findByBookingIdOrderByNameAsc(UUID bookingId);
    Optional<Delegate> findByPassCode(String passCode);
    boolean existsByPassCode(String passCode);
    long countByBookingId(UUID bookingId);
    long countByBookingIdAndCheckedInAtIsNotNull(UUID bookingId);
}
