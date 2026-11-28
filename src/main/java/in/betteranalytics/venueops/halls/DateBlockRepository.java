package in.betteranalytics.venueops.halls;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface DateBlockRepository extends JpaRepository<DateBlock, UUID> {
    List<DateBlock> findByBlockDateBetween(LocalDate from, LocalDate to);
}
