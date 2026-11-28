package in.betteranalytics.venueops.vendors;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VendorRepository extends JpaRepository<Vendor, UUID> {
    List<Vendor> findByActiveTrueOrderByCategoryAscNameAsc();
    List<Vendor> findByActiveTrueAndListedTrueOrderByCategoryAscNameAsc();
    Optional<Vendor> findFirstByCategoryAndInHouseTrueAndActiveTrue(String category);
}
