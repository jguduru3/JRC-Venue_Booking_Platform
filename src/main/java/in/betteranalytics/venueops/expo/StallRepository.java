package in.betteranalytics.venueops.expo;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface StallRepository extends JpaRepository<Stall, UUID> {
    List<Stall> findByExpoIdOrderByCodeAsc(UUID expoId);
    List<Stall> findByStatusAndHeldUntilBefore(Stall.Status status, LocalDate date);
}
