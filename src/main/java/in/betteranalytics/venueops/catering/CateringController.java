package in.betteranalytics.venueops.catering;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/catering")
@PreAuthorize("hasAnyRole('OWNER','MANAGER','COORDINATOR','KITCHEN')")
public class CateringController {
    private final CateringService service;

    public CateringController(CateringService service) {
        this.service = service;
    }

    public record DishRequest(@NotBlank String course, @NotBlank String name, boolean veg, @PositiveOrZero BigDecimal extraPrice, @Positive int portionGrams) {}
    public record MenuRequest(@NotNull UUID bookingId, @PositiveOrZero BigDecimal pricePerPlate) {}
    public record DishesRequest(@NotNull List<UUID> dishIds) {}
    public record CountsRequest(@Positive int headcount, @PositiveOrZero int jain, @PositiveOrZero int noOnionGarlic, @PositiveOrZero int diabetic) {}

    @GetMapping("/dishes")
    public List<Dish> dishes() {
        return service.dishes();
    }

    @PostMapping("/dishes")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','KITCHEN')")
    public Dish addDish(@Valid @RequestBody DishRequest r) {
        return service.addDish(r.course(), r.name(), r.veg(), r.extraPrice(), r.portionGrams());
    }

    @PostMapping("/menus")
    public Menu menu(@Valid @RequestBody MenuRequest r) {
        return service.menuFor(r.bookingId(), r.pricePerPlate());
    }

    @PutMapping("/menus/{id}/dishes")
    public Menu setDishes(@PathVariable UUID id, @Valid @RequestBody DishesRequest r) {
        return service.setDishes(id, r.dishIds());
    }

    @PutMapping("/menus/{id}/counts")
    public Menu counts(@PathVariable UUID id, @Valid @RequestBody CountsRequest r) {
        return service.setCounts(id, r.headcount(), r.jain(), r.noOnionGarlic(), r.diabetic());
    }

    @PostMapping("/menus/{id}/advance")
    public Menu advance(@PathVariable UUID id) {
        return service.advance(id);
    }

    @GetMapping("/menus/{id}/kitchen-sheet")
    public CateringService.KitchenSheet sheet(@PathVariable UUID id) {
        return service.sheet(id);
    }
}
