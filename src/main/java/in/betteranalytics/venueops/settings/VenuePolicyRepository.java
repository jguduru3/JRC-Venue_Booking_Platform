package in.betteranalytics.venueops.settings;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/** Tenant-scoped: Hibernate's tenant filter and RLS limit every query to the current venue's single row. */
public interface VenuePolicyRepository extends JpaRepository<VenuePolicyRecord, UUID> {
    Optional<VenuePolicyRecord> findFirstBy();
}
