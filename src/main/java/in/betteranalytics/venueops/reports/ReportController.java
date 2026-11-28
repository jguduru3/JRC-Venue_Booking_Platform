package in.betteranalytics.venueops.reports;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/reports")
public class ReportController {
    private final ReportService service;

    public ReportController(ReportService service) {
        this.service = service;
    }

    @GetMapping("/today")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','COORDINATOR','ACCOUNTS')")
    public ReportService.Today today() {
        return service.today();
    }

    @GetMapping("/monthly")
    @PreAuthorize("hasRole('OWNER')")
    public List<ReportService.MonthRow> monthly(@RequestParam(defaultValue = "12") int months) {
        return service.monthly(Math.max(1, Math.min(months, 36)));
    }
}
