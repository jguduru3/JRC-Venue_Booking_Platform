package in.betteranalytics.venueops.catering;

import in.betteranalytics.venueops.common.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "dishes")
public class Dish extends TenantScopedEntity {
    /** WELCOME, STARTER, MAIN, RICE, BREAD, DESSERT ... */
    @Column(nullable = false)
    private String course;
    @Column(nullable = false)
    private String name;
    @Column(nullable = false)
    private boolean veg = true;
    @Column(name = "extra_price", nullable = false)
    private BigDecimal extraPrice = BigDecimal.ZERO;
    @Column(name = "portion_grams", nullable = false)
    private int portionGrams = 100;

    protected Dish() {}

    public Dish(String course, String name, boolean veg, BigDecimal extraPrice, int portionGrams) {
        this.course = course;
        this.name = name;
        this.veg = veg;
        this.extraPrice = extraPrice;
        this.portionGrams = portionGrams;
    }

    public String getCourse() { return course; }
    public String getName() { return name; }
    public boolean isVeg() { return veg; }
    public BigDecimal getExtraPrice() { return extraPrice; }
    public int getPortionGrams() { return portionGrams; }
}
