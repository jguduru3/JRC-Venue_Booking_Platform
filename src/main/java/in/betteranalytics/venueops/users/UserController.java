package in.betteranalytics.venueops.users;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private final UserService service;

    public UserController(UserService service) {
        this.service = service;
    }

    public record InviteRequest(@Email @NotBlank String email, @NotBlank String name, String phone, @NotBlank String role) {}
    public record RoleRequest(@NotBlank String role) {}
    public record UserView(UUID id, String email, String name, String phone, String role, boolean active) {
        static UserView of(AppUser u) {
            return new UserView(u.getId(), u.getEmail(), u.getName(), u.getPhone(), u.getRole(), u.isActive());
        }
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('OWNER','MANAGER')")
    public List<UserView> list() {
        return service.list().stream().map(UserView::of).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('OWNER')")
    public UserView invite(@Valid @RequestBody InviteRequest r) {
        return UserView.of(service.invite(r.email(), r.name(), r.phone(), r.role()));
    }

    @PatchMapping("/{id}/role")
    @PreAuthorize("hasRole('OWNER')")
    public UserView role(@PathVariable UUID id, @Valid @RequestBody RoleRequest r) {
        return UserView.of(service.changeRole(id, r.role()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('OWNER')")
    public void deactivate(@PathVariable UUID id) {
        service.deactivate(id);
    }
}
