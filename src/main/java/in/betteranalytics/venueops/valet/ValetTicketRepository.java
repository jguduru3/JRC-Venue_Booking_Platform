package in.betteranalytics.venueops.valet;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ValetTicketRepository extends JpaRepository<ValetTicket, UUID> {
    Optional<ValetTicket> findByToken(String token);
    List<ValetTicket> findByStatusInOrderByRequestedAtAsc(Collection<ValetTicket.Status> statuses);
    long countByStatus(ValetTicket.Status status);
    List<ValetTicket> findByStatusAndDeliveredAtAfter(ValetTicket.Status status, Instant since);
}
