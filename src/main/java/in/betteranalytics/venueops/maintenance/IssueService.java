package in.betteranalytics.venueops.maintenance;

import in.betteranalytics.venueops.audit.AuditService;
import in.betteranalytics.venueops.common.BusinessException;
import in.betteranalytics.venueops.common.NotFoundException;
import in.betteranalytics.venueops.integration.StorageService;
import in.betteranalytics.venueops.security.CurrentUser;
import in.betteranalytics.venueops.tenancy.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

@Service
public class IssueService {
    private final IssueRepository issues;
    private final StorageService storage;
    private final AuditService audit;
    private final Clock clock;

    public IssueService(IssueRepository issues, StorageService storage, AuditService audit, Clock clock) {
        this.issues = issues;
        this.storage = storage;
        this.audit = audit;
        this.clock = clock;
    }

    public record Reported(Issue issue, StorageService.UploadUrl photoUpload) {}

    @Transactional
    public Reported report(String area, String description, String location, Issue.Priority priority,
                           Issue.Source source, UUID bookingId, boolean withPhoto, String photoContentType) {
        Issue i = issues.save(new Issue(area, description, location, priority == null ? Issue.Priority.MED : priority,
                source, CurrentUser.name(), bookingId));
        StorageService.UploadUrl upload = null;
        if (withPhoto) {
            String key = "tenants/" + TenantContext.require() + "/issues/" + i.getId() + ".jpg";
            i.setPhotoKey(key);
            upload = storage.signedUpload(key, photoContentType == null ? "image/jpeg" : photoContentType);
        }
        return new Reported(i, upload);
    }

    @Transactional
    public Issue assign(UUID id, String assignee) {
        Issue i = get(id);
        if (i.getStatus() == Issue.Status.RESOLVED) throw new BusinessException("ISSUE_RESOLVED", "Issue is already resolved");
        i.setAssignee(assignee);
        i.setStatus(Issue.Status.ASSIGNED);
        audit.record("ISSUE_ASSIGNED", "Issue", id, assignee);
        return i;
    }

    @Transactional
    public Issue start(UUID id) {
        Issue i = get(id);
        if (i.getStatus() != Issue.Status.ASSIGNED) throw new BusinessException("ISSUE_NOT_ASSIGNED", "Assign the issue first");
        i.setStatus(Issue.Status.IN_PROGRESS);
        return i;
    }

    @Transactional
    public Issue resolve(UUID id) {
        Issue i = get(id);
        if (i.getStatus() == Issue.Status.RESOLVED) return i;
        i.setStatus(Issue.Status.RESOLVED);
        i.setResolvedAt(clock.instant());
        audit.record("ISSUE_RESOLVED", "Issue", id, i.getDescription());
        return i;
    }

    @Transactional(readOnly = true)
    public Issue get(UUID id) {
        return issues.findById(id).orElseThrow(() -> new NotFoundException("Issue", id));
    }

    @Transactional(readOnly = true)
    public List<Issue> list(boolean openOnly) {
        return openOnly ? issues.findByStatusInOrderByCreatedAtDesc(EnumSet.of(Issue.Status.OPEN, Issue.Status.ASSIGNED, Issue.Status.IN_PROGRESS))
                : issues.findAllByOrderByCreatedAtDesc();
    }

    @Transactional(readOnly = true)
    public List<Issue> forBooking(UUID bookingId) {
        return issues.findByBookingIdOrderByCreatedAtDesc(bookingId);
    }

    @Transactional(readOnly = true)
    public String photoUrl(UUID id) {
        Issue i = get(id);
        return i.getPhotoKey() == null ? null : storage.signedDownload(i.getPhotoKey());
    }
}
