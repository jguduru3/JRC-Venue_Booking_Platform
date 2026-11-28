package in.betteranalytics.venueops.maintenance;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface IssueRepository extends JpaRepository<Issue, UUID> {
    List<Issue> findByStatusInOrderByCreatedAtDesc(Collection<Issue.Status> statuses);
    List<Issue> findAllByOrderByCreatedAtDesc();
    List<Issue> findByBookingIdOrderByCreatedAtDesc(UUID bookingId);
    long countByStatusNotAndPriority(Issue.Status status, Issue.Priority priority);
    long countByStatusNot(Issue.Status status);
}
