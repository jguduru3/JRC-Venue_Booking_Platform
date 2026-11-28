package in.betteranalytics.venueops.valet;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/valet")
@PreAuthorize("hasAnyRole('OWNER','MANAGER','VALET')")
public class ValetController {
    private final ValetService service;

    public ValetController(ValetService service) {
        this.service = service;
    }

    public record CheckInRequest(@NotBlank String car, @NotBlank String plate, String zone, UUID bookingId) {}
    public record RequestCar(String gate) {}
    public record AssignRequest(@NotBlank String driver) {}

    @PostMapping("/tickets")
    @ResponseStatus(HttpStatus.CREATED)
    public ValetTicket checkIn(@Valid @RequestBody CheckInRequest r) {
        return service.checkIn(r.car(), r.plate(), r.zone(), r.bookingId());
    }

    @GetMapping("/tickets/{token}")
    public ValetTicket get(@PathVariable String token) {
        return service.byToken(token);
    }

    @PostMapping("/tickets/{token}/request")
    public ValetTicket request(@PathVariable String token, @RequestBody(required = false) RequestCar r) {
        return service.request(token, r == null ? null : r.gate());
    }

    @PostMapping("/tickets/{token}/assign")
    public ValetTicket assign(@PathVariable String token, @Valid @RequestBody AssignRequest r) {
        return service.assign(token, r.driver());
    }

    @PostMapping("/tickets/{token}/advance")
    public ValetTicket advance(@PathVariable String token) {
        return service.advance(token);
    }

    @GetMapping("/board")
    public ValetService.Board board() {
        return service.board();
    }
}
