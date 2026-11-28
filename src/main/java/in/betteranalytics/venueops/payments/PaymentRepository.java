package in.betteranalytics.venueops.payments;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {
    @Query("select coalesce(sum(p.amount), 0) from Payment p where p.bookingId = :bookingId")
    BigDecimal sumByBookingId(UUID bookingId);

    @Query("select coalesce(sum(p.amount), 0) from Payment p where p.stallId = :stallId")
    BigDecimal sumByStallId(UUID stallId);

    List<Payment> findByBookingIdOrderByPaidOnAsc(UUID bookingId);

    List<Payment> findByPaidOnBetweenOrderByPaidOnDesc(LocalDate from, LocalDate to);

    Optional<Payment> findFirstByReference(String reference);
}
