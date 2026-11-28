package in.betteranalytics.venueops.corporate;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface SecurityDepositRepository extends JpaRepository<SecurityDeposit, UUID> {
    List<SecurityDeposit> findByStatus(String status);
    List<SecurityDeposit> findByBookingId(UUID bookingId);
}
