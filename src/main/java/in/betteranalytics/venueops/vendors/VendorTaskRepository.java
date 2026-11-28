package in.betteranalytics.venueops.vendors;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface VendorTaskRepository extends JpaRepository<VendorTask, UUID> {
    List<VendorTask> findByBookingIdOrderByDueDateAsc(UUID bookingId);
    long countByStatusNot(VendorTask.Status status);
}
