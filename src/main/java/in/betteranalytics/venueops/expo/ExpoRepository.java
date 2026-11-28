package in.betteranalytics.venueops.expo;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface ExpoRepository extends JpaRepository<Expo, UUID> {
    List<Expo> findByStartDateBetween(LocalDate from, LocalDate to);
    List<Expo> findAllByOrderByStartDateAsc();
}
