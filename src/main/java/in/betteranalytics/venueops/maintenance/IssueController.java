package in.betteranalytics.venueops.maintenance;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/issues")
@PreAuthorize("hasAnyRole('OWNER','MANAGER','COORDINATOR','MAINTENANCE','VALET','KITCHEN','ACCOUNTS')")
public class IssueController {
    private final IssueService service;

    public IssueController(IssueService service) {
        this.service = service;
    }

    public record ReportRequest(@NotBlank String area, @NotBlank String description, String location,
                                Issue.Priority priority, UUID bookingId, boolean withPhoto, String photoContentType) {}
    public record AssignRequest(@NotBlank String assignee) {}

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public IssueService.Reported report(@Valid @RequestBody ReportRequest r) {
        return service.report(r.area(), r.description(), r.location(), r.priority(), Issue.Source.STAFF, r.bookingId(),
                r.withPhoto(), r.photoContentType());
    }

    @GetMapping
    public List<Issue> list(@RequestParam(defaultValue = "true") boolean openOnly) {
        return service.list(openOnly);
    }

    @PostMapping("/{id}/assign")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','MAINTENANCE')")
    public Issue assign(@PathVariable UUID id, @Valid @RequestBody AssignRequest r) {
        return service.assign(id, r.assignee());
    }

    @PostMapping("/{id}/start")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','MAINTENANCE')")
    public Issue start(@PathVariable UUID id) {
        return service.start(id);
    }

    @PostMapping("/{id}/resolve")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','MAINTENANCE')")
    public Issue resolve(@PathVariable UUID id) {
        return service.resolve(id);
    }

    @GetMapping("/{id}/photo")
    public Map<String, String> photo(@PathVariable UUID id) {
        String url = service.photoUrl(id);
        return url == null ? Map.of() : Map.of("url", url);
    }
}
