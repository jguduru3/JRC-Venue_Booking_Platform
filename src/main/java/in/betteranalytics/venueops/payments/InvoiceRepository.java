package in.betteranalytics.venueops.payments;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InvoiceRepository extends JpaRepository<Invoice, UUID> {
    Optional<Invoice> findFirstByBookingId(UUID bookingId);
    Optional<Invoice> findFirstByStallId(UUID stallId);
    List<Invoice> findAllByOrderByIssuedOnDesc();
}
