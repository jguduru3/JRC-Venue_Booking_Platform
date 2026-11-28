package in.betteranalytics.venueops.vendors;

import in.betteranalytics.venueops.common.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "vendors")
public class Vendor extends TenantScopedEntity {
    /** CATERING, DECOR, PHOTO, PRIEST, MUSIC, AV, VALET, TRANSPORT, HOUSEKEEPING ... */
    @Column(nullable = false)
    private String category;
    @Column(nullable = false)
    private String name;
    private String phone;
    private BigDecimal rating;
    @Column(name = "in_house", nullable = false)
    private boolean inHouse;
    /** Shown to customers in the portal's vendor listing. */
    @Column(nullable = false)
    private boolean listed = true;
    @Column(nullable = false)
    private boolean active = true;

    protected Vendor() {}

    public Vendor(String category, String name, String phone, BigDecimal rating, boolean inHouse) {
        this.category = category;
        this.name = name;
        this.phone = phone;
        this.rating = rating;
        this.inHouse = inHouse;
    }

    public String getCategory() { return category; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public BigDecimal getRating() { return rating; }
    public void setRating(BigDecimal rating) { this.rating = rating; }
    public boolean isInHouse() { return inHouse; }
    public boolean isListed() { return listed; }
    public void setListed(boolean listed) { this.listed = listed; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
