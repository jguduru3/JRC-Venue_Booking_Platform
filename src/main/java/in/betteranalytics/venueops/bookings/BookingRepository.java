package in.betteranalytics.venueops.bookings;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface BookingRepository extends JpaRepository<Booking, UUID> {

    /** Candidates that may overlap [from, to]. Events are at most 30 days incl. setup, so look back 40. */
    @Query("select b from Booking b where b.status = in.betteranalytics.venueops.bookings.BookingStatus.CONFIRMED " +
           "and b.startDate <= :to and b.startDate >= :lookBack")
    List<Booking> findConfirmedStartingBetween(LocalDate lookBack, LocalDate to);

    List<Booking> findByStatusAndStartDateGreaterThanEqualOrderByStartDateAsc(BookingStatus status, LocalDate from);

    List<Booking> findByStartDateBetweenOrderByStartDateAsc(LocalDate from, LocalDate to);

    List<Booking> findByStatus(BookingStatus status);
}
