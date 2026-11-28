package in.betteranalytics.venueops.halls;

import in.betteranalytics.venueops.common.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

@Entity
@Table(name = "halls")
public class Hall extends TenantScopedEntity {
    @Column(nullable = false)
    private String name;
    @Column(nullable = false)
    private int capacity;
    @Column(name = "base_rent", nullable = false)
    private BigDecimal baseRent;
    /** Comma-separated section codes for splittable halls, e.g. "A,B". Null = not splittable. */
    @Column(name = "section_codes")
    private String sectionCodes;
    @Column(name = "sort_order", nullable = false)
    private int sortOrder;
    @Column(nullable = false)
    private boolean active = true;

    protected Hall() {}

    public Hall(String name, int capacity, BigDecimal baseRent, String sectionCodes, int sortOrder) {
        this.name = name;
        this.capacity = capacity;
        this.baseRent = baseRent;
        this.sectionCodes = sectionCodes;
        this.sortOrder = sortOrder;
    }

    public List<String> sections() {
        if (sectionCodes == null || sectionCodes.isBlank()) return List.of();
        return Arrays.stream(sectionCodes.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public int getCapacity() { return capacity; }
    public void setCapacity(int capacity) { this.capacity = capacity; }
    public BigDecimal getBaseRent() { return baseRent; }
    public void setBaseRent(BigDecimal baseRent) { this.baseRent = baseRent; }
    public String getSectionCodes() { return sectionCodes; }
    public void setSectionCodes(String sectionCodes) { this.sectionCodes = sectionCodes; }
    public int getSortOrder() { return sortOrder; }
    public void setSortOrder(int sortOrder) { this.sortOrder = sortOrder; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
