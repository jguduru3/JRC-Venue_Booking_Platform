package in.betteranalytics.venueops.audit;

import in.betteranalytics.venueops.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Append-only record of who did what. Written in the caller's transaction so it commits with the change. */
@Service
public class AuditService {
    private final AuditRepository repo;

    public AuditService(AuditRepository repo) {
        this.repo = repo;
    }

    @Transactional
    public void record(String action, String entityType, Object entityId, String details) {
        repo.save(new AuditEvent(CurrentUser.name(), action, entityType,
                entityId == null ? null : entityId.toString(), details));
    }
}
