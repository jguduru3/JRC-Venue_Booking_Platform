package in.betteranalytics.venueops.enquiries;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface EnquiryRepository extends JpaRepository<Enquiry, UUID> {
    List<Enquiry> findByStageOrderByCreatedAtDesc(EnquiryStage stage);

    List<Enquiry> findAllByOrderByCreatedAtDesc();

    List<Enquiry> findByStageInAndFollowUpOnBefore(Collection<EnquiryStage> stages, LocalDate date);

    List<Enquiry> findByStageInAndFollowUpOn(Collection<EnquiryStage> stages, LocalDate date);

    long countByCreatedAtAfter(Instant since);

    long countByCreatedAtGreaterThanEqual(Instant from);

    long countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(Instant from, Instant to);

    long countByStage(EnquiryStage stage);

    @Query("select count(e) from Enquiry e where e.owner = :owner and e.stage not in (in.betteranalytics.venueops.enquiries.EnquiryStage.WON, in.betteranalytics.venueops.enquiries.EnquiryStage.LOST)")
    long countOpenByOwner(String owner);
}
