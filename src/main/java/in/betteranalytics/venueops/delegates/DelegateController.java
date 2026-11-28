package in.betteranalytics.venueops.delegates;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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
import java.util.UUID;

@RestController
@RequestMapping("/api/delegates")
@PreAuthorize("hasAnyRole('OWNER','MANAGER','COORDINATOR')")
public class DelegateController {
    private final DelegateService service;

    public DelegateController(DelegateService service) {
        this.service = service;
    }

    public record RegisterRequest(@NotNull UUID bookingId, @NotBlank String name, String email, String phone, String company, String type) {}
    public record ImportRequest(@NotNull UUID bookingId, @NotBlank String csv) {}

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Delegate register(@Valid @RequestBody RegisterRequest r) {
        return service.register(r.bookingId(), r.name(), r.email(), r.phone(), r.company(), r.type());
    }

    @PostMapping("/import")
    @ResponseStatus(HttpStatus.CREATED)
    public List<Delegate> importCsv(@Valid @RequestBody ImportRequest r) {
        return service.importCsv(r.bookingId(), r.csv());
    }

    @PostMapping("/check-in/{passCode}")
    public DelegateService.CheckIn checkIn(@PathVariable String passCode) {
        return service.checkIn(passCode);
    }

    @GetMapping
    public List<Delegate> list(@RequestParam UUID bookingId) {
        return service.list(bookingId);
    }

    @GetMapping("/stats")
    public DelegateService.Stats stats(@RequestParam UUID bookingId) {
        return service.stats(bookingId);
    }
}
