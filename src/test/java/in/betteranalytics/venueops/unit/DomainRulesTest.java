package in.betteranalytics.venueops.unit;

import in.betteranalytics.venueops.bookings.Occupancy;
import in.betteranalytics.venueops.bookings.PackageType;
import in.betteranalytics.venueops.bookings.PaymentSchedule;
import in.betteranalytics.venueops.bookings.PricingService;
import in.betteranalytics.venueops.common.IndianFinancialYear;
import in.betteranalytics.venueops.common.LineItem;
import in.betteranalytics.venueops.enquiries.EnquiryStage;
import in.betteranalytics.venueops.halls.Slot;
import in.betteranalytics.venueops.integration.HmacVerifier;
import in.betteranalytics.venueops.payments.GstCalculator;
import in.betteranalytics.venueops.valet.ValetTicket;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Pure business rules: no Spring, no database. */
class DomainRulesTest {

    static BigDecimal bd(String s) { return new BigDecimal(s); }

    static final in.betteranalytics.venueops.settings.VenuePolicy POLICY = in.betteranalytics.venueops.settings.VenuePolicy.defaults();

    static PricingService.RentBasis fullDay(String rentPerDay, int days) {
        return new PricingService.RentBasis(bd(rentPerDay), Slot.FULL_DAY, false, days, 0);
    }

    @Nested
    class Pricing {
        final PricingService pricing = new PricingService();

        @Test
        void inHousePackageGetsEightPercentOffServicesThenGst() {
            var p = pricing.price(POLICY, fullDay("150000", 1), PackageType.IN_HOUSE,
                    List.of(new LineItem("CATERING", "Menu", bd("600"), bd("825"))));
            assertThat(p.hallRent()).isEqualByComparingTo("150000.00");
            assertThat(p.services()).isEqualByComparingTo("495000.00");
            assertThat(p.discount()).isEqualByComparingTo("39600.00");
            assertThat(p.taxable()).isEqualByComparingTo("605400.00");
            assertThat(p.gst()).isEqualByComparingTo("108972.00");
            assertThat(p.total()).isEqualByComparingTo("714372.00");
        }

        @Test
        void customPackageHasNoDiscountAndRentScalesWithDays() {
            var p = pricing.price(POLICY, fullDay("60000", 3), PackageType.CUSTOM, List.of());
            assertThat(p.discount()).isEqualByComparingTo("0");
            assertThat(p.taxable()).isEqualByComparingTo("180000.00");
            assertThat(p.total()).isEqualByComparingTo("212400.00");
        }

        @Test
        void zeroDaysRejected() {
            assertThatThrownBy(() -> pricing.price(POLICY, fullDay("1", 0), PackageType.CUSTOM, List.of()))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class Schedule {
        @Test
        void splitsTwentyFiveFiftyTwentyFiveAndSumsExactly() {
            LocalDate today = LocalDate.of(2026, 11, 20);
            var dues = PaymentSchedule.build(POLICY, bd("714372.01"), today, LocalDate.of(2027, 2, 10));
            assertThat(dues).hasSize(3);
            assertThat(dues.get(0).dueDate()).isEqualTo(today);
            assertThat(dues.get(1).dueDate()).isEqualTo(LocalDate.of(2027, 1, 11));
            assertThat(dues.get(2).dueDate()).isEqualTo(LocalDate.of(2027, 2, 7));
            BigDecimal sum = dues.stream().map(PaymentSchedule.Due::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
            assertThat(sum).isEqualByComparingTo("714372.01");
        }

        @Test
        void neverSchedulesInThePastForNearEvents() {
            LocalDate today = LocalDate.of(2026, 11, 20);
            var dues = PaymentSchedule.build(POLICY, bd("1000"), today, today.plusDays(3));
            assertThat(dues).allSatisfy(d -> assertThat(d.dueDate()).isEqualTo(today));
        }
    }

    @Nested
    class Clashes {
        final UUID hall = UUID.randomUUID();
        final LocalDate d = LocalDate.of(2026, 12, 6);

        Occupancy occ(String section, Slot slot, LocalDate from, LocalDate to) {
            return new Occupancy("BOOKING", UUID.randomUUID(), "x", hall, section, slot, from, to);
        }

        @Test
        void sameHallSameDayFullDayClashes() {
            assertThat(occ(null, Slot.FULL_DAY, d, d).conflictsWith(occ(null, Slot.EVENING, d, d))).isTrue();
        }

        @Test
        void morningAndEveningShareADay() {
            assertThat(occ(null, Slot.MORNING, d, d).conflictsWith(occ(null, Slot.EVENING, d, d))).isFalse();
        }

        @Test
        void differentSectionsShareTheHallButWholeHallBlocksBoth() {
            assertThat(occ("A", Slot.FULL_DAY, d, d).conflictsWith(occ("B", Slot.FULL_DAY, d, d))).isFalse();
            assertThat(occ("A", Slot.FULL_DAY, d, d).conflictsWith(occ(null, Slot.FULL_DAY, d, d))).isTrue();
        }

        @Test
        void setupDayCountsAsOccupied() {
            assertThat(occ(null, Slot.FULL_DAY, d.minusDays(1), d).conflictsWith(occ(null, Slot.FULL_DAY, d.minusDays(1), d.minusDays(1)))).isTrue();
            assertThat(occ(null, Slot.FULL_DAY, d, d).conflictsWith(occ(null, Slot.FULL_DAY, d.plusDays(1), d.plusDays(2)))).isFalse();
        }

        @Test
        void differentHallsNeverClash() {
            Occupancy other = new Occupancy("BOOKING", UUID.randomUUID(), "y", UUID.randomUUID(), null, Slot.FULL_DAY, d, d);
            assertThat(occ(null, Slot.FULL_DAY, d, d).conflictsWith(other)).isFalse();
        }
    }

    @Nested
    class Gst {
        @Test
        void intraStateSplitsCgstSgst() {
            var s = GstCalculator.split(bd("100000"), "36", "36");
            assertThat(s.cgst()).isEqualByComparingTo("9000.00");
            assertThat(s.sgst()).isEqualByComparingTo("9000.00");
            assertThat(s.igst()).isEqualByComparingTo("0");
            assertThat(s.total()).isEqualByComparingTo("118000.00");
        }

        @Test
        void interStateUsesIgst() {
            var s = GstCalculator.split(bd("100000"), "36", GstCalculator.stateOf("29AABCT1234K1Z2", "36"));
            assertThat(s.igst()).isEqualByComparingTo("18000.00");
            assertThat(s.cgst()).isEqualByComparingTo("0");
        }

        @Test
        void oddPaiseStillSumExactly() {
            var s = GstCalculator.split(bd("100.05"), "36", "36");
            assertThat(s.cgst().add(s.sgst())).isEqualByComparingTo(s.total().subtract(s.taxable()));
        }
    }

    @Test
    void financialYear() {
        assertThat(IndianFinancialYear.of(LocalDate.of(2026, 11, 20))).isEqualTo("2026-27");
        assertThat(IndianFinancialYear.of(LocalDate.of(2027, 3, 31))).isEqualTo("2026-27");
        assertThat(IndianFinancialYear.of(LocalDate.of(2027, 4, 1))).isEqualTo("2027-28");
    }

    @Test
    void hmacSignatures() {
        String sig = HmacVerifier.sign("secret", "{\"a\":1}");
        assertThat(HmacVerifier.verify("secret", "{\"a\":1}", sig)).isTrue();
        assertThat(HmacVerifier.verify("secret", "{\"a\":2}", sig)).isFalse();
        assertThat(HmacVerifier.verify("other", "{\"a\":1}", sig)).isFalse();
        assertThat(HmacVerifier.verify("secret", "{\"a\":1}", null)).isFalse();
    }

    @Test
    void enquiryStagesNeverAutoAdvanceToWon() {
        assertThat(EnquiryStage.NEW.next()).isEqualTo(EnquiryStage.CONTACTED);
        assertThat(EnquiryStage.INTERESTED.next()).isEqualTo(EnquiryStage.INTERESTED);
        assertThat(EnquiryStage.LOST.isOpen()).isFalse();
    }

    @Test
    void valetSteps() {
        assertThat(ValetTicket.Status.ASSIGNED.next()).isEqualTo(ValetTicket.Status.ON_THE_WAY);
        assertThat(ValetTicket.Status.AT_GATE.next()).isEqualTo(ValetTicket.Status.DELIVERED);
        assertThatThrownBy(ValetTicket.Status.PARKED::next).isInstanceOf(IllegalStateException.class);
    }
}
