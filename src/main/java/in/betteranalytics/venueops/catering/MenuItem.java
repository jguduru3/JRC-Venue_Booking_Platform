package in.betteranalytics.venueops.catering;

import in.betteranalytics.venueops.common.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "menu_items")
public class MenuItem extends TenantScopedEntity {
    @Column(name = "menu_id", nullable = false)
    private UUID menuId;
    @Column(name = "dish_id", nullable = false)
    private UUID dishId;

    protected MenuItem() {}

    public MenuItem(UUID menuId, UUID dishId) {
        this.menuId = menuId;
        this.dishId = dishId;
    }

    public UUID getMenuId() { return menuId; }
    public UUID getDishId() { return dishId; }
}
