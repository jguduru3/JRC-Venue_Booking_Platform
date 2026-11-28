package in.betteranalytics.venueops.vendors;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/vendors")
@PreAuthorize("hasAnyRole('OWNER','MANAGER','COORDINATOR')")
public class VendorController {
    private final VendorService service;

    public VendorController(VendorService service) {
        this.service = service;
    }

    public record VendorRequest(@NotBlank String category, @NotBlank String name, String phone,
                                @DecimalMin("0") @DecimalMax("5") BigDecimal rating, boolean inHouse) {}
    public record VendorPatch(String name, String phone, @DecimalMin("0") @DecimalMax("5") BigDecimal rating, Boolean listed, Boolean active) {}
    public record TaskRequest(@NotNull UUID bookingId, UUID vendorId, @NotBlank String task, @NotNull LocalDate dueDate) {}
    public record TaskStatusRequest(@NotNull VendorTask.Status status, UUID vendorId) {}

    @GetMapping
    public List<Vendor> list(@RequestParam(defaultValue = "false") boolean listedOnly) {
        return service.list(listedOnly);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OWNER','MANAGER')")
    public Vendor create(@Valid @RequestBody VendorRequest r) {
        return service.create(r.category(), r.name(), r.phone(), r.rating(), r.inHouse());
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER')")
    public Vendor update(@PathVariable UUID id, @Valid @RequestBody VendorPatch r) {
        return service.update(id, r.name(), r.phone(), r.rating(), r.listed(), r.active());
    }

    @GetMapping("/tasks")
    public List<VendorTask> tasks(@RequestParam UUID bookingId) {
        return service.tasks(bookingId);
    }

    @PostMapping("/tasks")
    @ResponseStatus(HttpStatus.CREATED)
    public VendorTask addTask(@Valid @RequestBody TaskRequest r) {
        return service.addTask(r.bookingId(), r.vendorId(), r.task(), r.dueDate());
    }

    @PatchMapping("/tasks/{id}")
    public VendorTask setStatus(@PathVariable UUID id, @Valid @RequestBody TaskStatusRequest r) {
        return service.setTaskStatus(id, r.status(), r.vendorId());
    }
}
