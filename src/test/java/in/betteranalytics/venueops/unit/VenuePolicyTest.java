package in.betteranalytics.venueops.unit;

import in.betteranalytics.venueops.bookings.CancellationPolicy;
import in.betteranalytics.venueops.bookings.PackageType;
import in.betteranalytics.venueops.bookings.PaymentSchedule;
import in.betteranalytics.venueops.bookings.PricingService;
import in.betteranalytics.venueops.halls.Slot;
import in.betteranalytics.venueops.settings.VenuePolicy;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Per-venue commercial rules. Defaults are the approved UI's numbers (frontend/demo.html). */
class VenuePolicyTest {

    static BigDecimal bd(String s) { return new BigDecimal(s); }

    final VenuePolicy defaults = VenuePolicy.defaults();
    final LocalDate today = LocalDate.of(2026, 11, 20);

    @Nested
    class Defaults {
        @Test
        void matchTheApprovedUi() {
            assertThat(defaults.cancellationTiers()).containsExactly(
                    new VenuePolicy.RefundTier(60, 90), new VenuePolicy.RefundTier(30, 50),
                    new VenuePolicy.RefundTier(7, 25), new VenuePolicy.RefundTier(0, 0));
            assertThat(defaults.advancePct()).isEqualTo(25);
            assertThat(defaults.secondPct()).isEqualTo(50);
            assertThat(defaults.secondDueDaysBefore()).isEqualTo(30);
            assertThat(defaults.balanceDueDaysBefore()).isEqualTo(3);
            assertThat(defaults.halfDayRentPct()).isEqualTo(60);
            assertThat(defaults.sectionRentPct()).isEqualTo(55);
            assertThat(defaults.setupDayRentPct()).isEqualTo(50);
            assertThat(defaults.inHouseDiscountPct()).isEqualTo(8);
        }
    }

    @Nested
    class Validation {
        @Test
        void refundPercentMustBeZeroToHundred() {
            assertThatThrownBy(() -> withTiers(List.of(new VenuePolicy.RefundTier(30, 120), new VenuePolicy.RefundTier(0, 0))))
                    .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("refund");
        }

        @Test
        void tiersMustCoverCancellationsRightUpToTheEvent() {
            assertThatThrownBy(() -> withTiers(List.of(new VenuePolicy.RefundTier(30, 50))))
                    .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("0 days");
        }

        @Test
        void tierDaysMustBeDistinct() {
            assertThatThrownBy(() -> withTiers(List.of(new VenuePolicy.RefundTier(30, 50),
                    new VenuePolicy.RefundTier(30, 40), new VenuePolicy.RefundTier(0, 0))))
                    .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("distinct");
        }

        @Test
        void refundCannotGrowAsTheEventGetsCloser() {
            assertThatThrownBy(() -> withTiers(List.of(new VenuePolicy.RefundTier(60, 20),
                    new VenuePolicy.RefundTier(0, 50))))
                    .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("closer");
        }

        @Test
        void tiersAreStoredLongestNoticeFirst() {
            VenuePolicy p = withTiers(List.of(new VenuePolicy.RefundTier(0, 0), new VenuePolicy.RefundTier(45, 80)));
            assertThat(p.cancellationTiers()).extracting(VenuePolicy.RefundTier::minDaysBefore).containsExactly(45, 0);
        }

        @Test
        void instalmentsCannotExceedTheTotal() {
            assertThatThrownBy(() -> new VenuePolicy(defaults.cancellationTiers(), 60, 50, 30, 3, 60, 55, 50, 8))
                    .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("100");
        }

        @Test
        void balanceFallsDueAfterTheSecondInstalment() {
            assertThatThrownBy(() -> new VenuePolicy(defaults.cancellationTiers(), 25, 50, 10, 20, 60, 55, 50, 8))
                    .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("balance");
        }

        @Test
        void rentFactorsAreOneToHundredPercent() {
            assertThatThrownBy(() -> new VenuePolicy(defaults.cancellationTiers(), 25, 50, 30, 3, 0, 55, 50, 8))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new VenuePolicy(defaults.cancellationTiers(), 25, 50, 30, 3, 60, 101, 50, 8))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        VenuePolicy withTiers(List<VenuePolicy.RefundTier> tiers) {
            return new VenuePolicy(tiers, 25, 50, 30, 3, 60, 55, 50, 8);
        }
    }

    @Nested
    class Cancellation {
        @Test
        void defaultTiersRefundNinetyFiftyTwentyFiveNothing() {
            assertThat(refundAt(60)).isEqualByComparingTo("90000.00");
            assertThat(refundAt(59)).isEqualByComparingTo("50000.00");
            assertThat(refundAt(30)).isEqualByComparingTo("50000.00");
            assertThat(refundAt(29)).isEqualByComparingTo("25000.00");
            assertThat(refundAt(7)).isEqualByComparingTo("25000.00");
            assertThat(refundAt(6)).isEqualByComparingTo("0.00");
        }

        @Test
        void cancellingOnOrAfterTheEventDayRefundsNothing() {
            assertThat(refundAt(0)).isEqualByComparingTo("0.00");
            assertThat(refundAt(-2)).isEqualByComparingTo("0.00");
        }

        BigDecimal refundAt(int daysBefore) {
            return CancellationPolicy.refund(defaults, bd("100000"), today, today.plusDays(daysBefore));
        }
    }

    @Nested
    class Schedule {
        @Test
        void balanceIsDueThreeDaysBeforeByDefault() {
            var dues = PaymentSchedule.build(defaults, bd("100000"), today, LocalDate.of(2027, 2, 10));
            assertThat(dues).extracting(PaymentSchedule.Due::dueDate).containsExactly(
                    today, LocalDate.of(2027, 1, 11), LocalDate.of(2027, 2, 7));
            assertThat(dues).extracting(PaymentSchedule.Due::amount).usingComparatorForType(BigDecimal::compareTo, BigDecimal.class)
                    .containsExactly(bd("25000.00"), bd("50000.00"), bd("25000.00"));
        }

        @Test
        void followsTheVenuesPercentagesAndLabels() {
            VenuePolicy p = new VenuePolicy(defaults.cancellationTiers(), 30, 40, 20, 5, 60, 55, 50, 8);
            var dues = PaymentSchedule.build(p, bd("100000"), today, LocalDate.of(2027, 2, 10));
            assertThat(dues).extracting(PaymentSchedule.Due::label)
                    .containsExactly("Advance (30%)", "Second instalment (40%)", "Balance (30%)");
            assertThat(dues.get(2).dueDate()).isEqualTo(LocalDate.of(2027, 2, 5));
        }
    }

    @Nested
    class HallRent {
        final PricingService pricing = new PricingService();

        BigDecimal rent(String base, Slot slot, boolean section, int days, int setupAndTeardownDays) {
            return pricing.price(defaults, new PricingService.RentBasis(bd(base), slot, section, days, setupAndTeardownDays),
                    PackageType.CUSTOM, List.of()).hallRent();
        }

        @Test
        void fullDayWholeHallIsBaseRentPerDay() {
            assertThat(rent("150000", Slot.FULL_DAY, false, 2, 0)).isEqualByComparingTo("300000.00");
        }

        @Test
        void halfDaySlotIsSixtyPercent() {
            assertThat(rent("150000", Slot.MORNING, false, 1, 0)).isEqualByComparingTo("90000.00");
            assertThat(rent("150000", Slot.EVENING, false, 1, 0)).isEqualByComparingTo("90000.00");
        }

        @Test
        void oneSectionIsFiftyFivePercent() {
            assertThat(rent("150000", Slot.FULL_DAY, true, 1, 0)).isEqualByComparingTo("82500.00");
        }

        @Test
        void sectionAndHalfDayCombine() {
            assertThat(rent("150000", Slot.EVENING, true, 1, 0)).isEqualByComparingTo("49500.00");
        }

        @Test
        void dayRentIsRoundedToTheNearestHundredRupees() {
            // 33,333 x 60% = 19,999.80 -> 20,000 per day
            assertThat(rent("33333", Slot.MORNING, false, 3, 0)).isEqualByComparingTo("60000.00");
        }

        @Test
        void setupAndTeardownDaysAreHalfRentWithSectionFactorButNoSlotFactor() {
            // event day 150,000 x 60% = 90,000; each setup/teardown day 150,000 x 50% = 75,000
            assertThat(rent("150000", Slot.MORNING, false, 1, 2)).isEqualByComparingTo("240000.00");
            // with a section: event 49,500; setup 150,000 x 55% x 50% = 41,250 -> 41,300
            assertThat(rent("150000", Slot.MORNING, true, 1, 1)).isEqualByComparingTo("90800.00");
        }

        @Test
        void inHouseDiscountComesFromThePolicy() {
            VenuePolicy p = new VenuePolicy(defaults.cancellationTiers(), 25, 50, 30, 3, 60, 55, 50, 10);
            var price = pricing.price(p, new PricingService.RentBasis(bd("0"), Slot.FULL_DAY, false, 1, 0),
                    PackageType.IN_HOUSE, List.of(new in.betteranalytics.venueops.common.LineItem("CATERING", "Menu", bd("100"), bd("1000"))));
            assertThat(price.discount()).isEqualByComparingTo("10000.00");
        }
    }
}
