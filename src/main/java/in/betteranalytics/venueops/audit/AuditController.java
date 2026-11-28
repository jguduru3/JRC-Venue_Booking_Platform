package in.betteranalytics.venueops.audit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@RequestMapping("/api/audit")
public class AuditController {
    private final AuditRepository repo;

    public AuditController(AuditRepository repo) {
        this.repo = repo;
    }

    public record AuditView(Instant at, String actor, String action, String entityType, String entityId, String details) {}

    @GetMapping
    @PreAuthorize("hasRole('OWNER')")
    public Page<AuditView> list(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size) {
        return repo.findAllByOrderByCreatedAtDesc(PageRequest.of(page, Math.min(size, 200)))
                .map(a -> new AuditView(a.getCreatedAt(), a.getActor(), a.getAction(), a.getEntityType(), a.getEntityId(), a.getDetails()));
    }
}
