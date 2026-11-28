package in.betteranalytics.venueops.corporate;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface QuotationRepository extends JpaRepository<Quotation, UUID> {
    List<Quotation> findByEnquiryIdOrderByCreatedAtDesc(UUID enquiryId);
    List<Quotation> findByStatusAndValidUntilBefore(QuotationStatus status, LocalDate date);
    List<Quotation> findAllByOrderByCreatedAtDesc();
}
