package in.betteranalytics.venueops.catering;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface MenuItemRepository extends JpaRepository<MenuItem, UUID> {
    List<MenuItem> findByMenuId(UUID menuId);

    @Modifying
    @Query("delete from MenuItem m where m.menuId = :menuId")
    void deleteByMenuId(UUID menuId);
}
