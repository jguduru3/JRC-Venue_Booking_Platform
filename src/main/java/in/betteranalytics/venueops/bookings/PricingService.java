package in.betteranalytics.venueops.bookings;

import in.betteranalytics.venueops.common.LineItem;
import in.betteranalytics.venueops.common.Money;
import in.betteranalytics.venueops.halls.Slot;
import in.betteranalytics.venueops.settings.VenuePolicy;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Hall rent + services, the in-house discount on services, then 18% GST.
 * Day rent = base x section factor x half-day factor, rounded to the nearest Rs 100.
 * Setup/teardown days = base x section factor x setup factor (no slot factor), also rounded to Rs 100.
 */
@Component
public class PricingService {

    public record Pricing(BigDecimal hallRent, BigDecimal services, BigDecimal discount,
                          BigDecimal taxable, BigDecimal gst, BigDecimal total) {}

    /** What the hall rent depends on. */
    public record RentBasis(BigDecimal baseRentPerDay, Slot slot, boolean oneSection, int days, int setupAndTeardownDays) {}

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    public Pricing price(VenuePolicy policy, RentBasis basis, PackageType pkg, List<LineItem> services) {
        if (basis.days() < 1) throw new IllegalArgumentException("days must be >= 1");
        if (basis.setupAndTeardownDays() < 0) throw new IllegalArgumentException("setup/teardown days cannot be negative");
        int sectionPct = basis.oneSection() ? policy.sectionRentPct() : 100;
        int slotPct = basis.slot() == null || basis.slot() == Slot.FULL_DAY ? 100 : policy.halfDayRentPct();
        BigDecimal dayRent = roundToHundred(basis.baseRentPerDay(), sectionPct, slotPct);
        BigDecimal setupRent = roundToHundred(basis.baseRentPerDay(), sectionPct, policy.setupDayRentPct());
        BigDecimal rent = Money.round(dayRent.multiply(BigDecimal.valueOf(basis.days()))
                .add(setupRent.multiply(BigDecimal.valueOf(basis.setupAndTeardownDays()))));

        BigDecimal svc = Money.round(services.stream().map(LineItem::amount).reduce(BigDecimal.ZERO, BigDecimal::add));
        BigDecimal discount = pkg == PackageType.IN_HOUSE ? Money.percent(svc, policy.inHouseDiscountPct()) : Money.zero();
        BigDecimal taxable = Money.round(rent.add(svc).subtract(discount));
        BigDecimal gst = Money.gst(taxable);
        return new Pricing(rent, svc, discount, taxable, gst, Money.round(taxable.add(gst)));
    }

    private static BigDecimal roundToHundred(BigDecimal base, int pctA, int pctB) {
        BigDecimal v = base.multiply(BigDecimal.valueOf(pctA)).multiply(BigDecimal.valueOf(pctB))
                .divide(BigDecimal.valueOf(10_000), 10, RoundingMode.HALF_UP);
        return v.divide(HUNDRED, 0, RoundingMode.HALF_UP).multiply(HUNDRED);
    }
}
