package in.betteranalytics.venueops.enquiries;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface EnquiryLogRepository extends JpaRepository<EnquiryLog, UUID> {
    List<EnquiryLog> findByEnquiryIdOrderByCreatedAtAsc(UUID enquiryId);
}
