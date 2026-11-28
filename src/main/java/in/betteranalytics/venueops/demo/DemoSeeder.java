package in.betteranalytics.venueops.demo;

import in.betteranalytics.venueops.bookings.Booking;
import in.betteranalytics.venueops.bookings.BookingService;
import in.betteranalytics.venueops.bookings.PackageType;
import in.betteranalytics.venueops.catering.CateringService;
import in.betteranalytics.venueops.common.LineItem;
import in.betteranalytics.venueops.enquiries.Enquiry;
import in.betteranalytics.venueops.enquiries.EnquiryService;
import in.betteranalytics.venueops.enquiries.EnquirySource;
import in.betteranalytics.venueops.expo.ExpoService;
import in.betteranalytics.venueops.halls.Hall;
import in.betteranalytics.venueops.halls.HallService;
import in.betteranalytics.venueops.halls.Slot;
import in.betteranalytics.venueops.maintenance.Issue;
import in.betteranalytics.venueops.maintenance.IssueService;
import in.betteranalytics.venueops.payments.PaymentMode;
import in.betteranalytics.venueops.payments.PaymentService;
import in.betteranalytics.venueops.publicapi.OnboardingService;
import in.betteranalytics.venueops.tenancy.Tenant;
import in.betteranalytics.venueops.tenancy.TenantContext;
import in.betteranalytics.venueops.tenancy.TenantPlan;
import in.betteranalytics.venueops.tenancy.TenantRepository;
import in.betteranalytics.venueops.users.UserService;
import in.betteranalytics.venueops.valet.ValetService;
import in.betteranalytics.venueops.vendors.VendorService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/** Local only (app.seed-demo=true): creates the JRC Conventions demo venue with realistic data. */
@Component
@ConditionalOnProperty(name = "app.seed-demo", havingValue = "true")
public class DemoSeeder {
    private static final Logger log = LoggerFactory.getLogger(DemoSeeder.class);

    private final TenantRepository tenants;
    private final OnboardingService onboarding;
    private final HallService halls;
    private final UserService users;
    private final VendorService vendors;
    private final CateringService catering;
    private final EnquiryService enquiries;
    private final BookingService bookings;
    private final PaymentService payments;
    private final IssueService issues;
    private final ExpoService expos;
    private final ValetService valet;
    private final Clock clock;

    public DemoSeeder(TenantRepository tenants, OnboardingService onboarding, HallService halls, UserService users,
                      VendorService vendors, CateringService catering, EnquiryService enquiries, BookingService bookings,
                      PaymentService payments, IssueService issues, ExpoService expos, ValetService valet, Clock clock) {
        this.tenants = tenants;
        this.onboarding = onboarding;
        this.halls = halls;
        this.users = users;
        this.vendors = vendors;
        this.catering = catering;
        this.enquiries = enquiries;
        this.bookings = bookings;
        this.payments = payments;
        this.issues = issues;
        this.expos = expos;
        this.valet = valet;
        this.clock = clock;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void seed() {
        if (tenants.existsBySlug("jrc")) return;
        Tenant t = onboarding.signup(new OnboardingService.Signup("JRC Conventions & Trade Fairs", "jrc", "JRC Owner",
                "owner@jrc.example", "9848000000", "36", "36ABCDE1234F1Z5", TenantPlan.PROFESSIONAL));
        TenantContext.runAs(t.getId(), () -> seedVenue());
        log.info("Seeded demo tenant 'jrc'. Get a token: POST /api/dev/token {\"tenantSlug\":\"jrc\",\"role\":\"OWNER\"}");
    }

    private void seedVenue() {
        LocalDate today = LocalDate.now(clock);
        Hall lawn = halls.create("Grand Lawn", 2000, new BigDecimal("250000"), null);
        Hall mandapam = halls.create("Kalyana Mandapam", 1000, new BigDecimal("150000"), "A,B");
        Hall banquet = halls.create("Mini Banquet", 300, new BigDecimal("60000"), null);

        users.invite("prasad@jrc.example", "Prasad", "9848011111", "MANAGER");
        users.invite("ravi@jrc.example", "Ravi", "9848022222", "COORDINATOR");
        users.invite("lakshmi@jrc.example", "Lakshmi", "9848033333", "COORDINATOR");
        users.invite("suresh@jrc.example", "Suresh", "9848044444", "MAINTENANCE");
        users.invite("accounts@jrc.example", "Anitha", "9848055555", "ACCOUNTS");

        vendors.create("CATERING", "Annapurna Caterers", "9848011002", new BigDecimal("4.8"), true);
        vendors.create("DECOR", "Sri Lakshmi Decorators", "9848011003", new BigDecimal("4.7"), true);
        vendors.create("AV", "Deccan Sound & Light", "9848011004", new BigDecimal("4.5"), true);
        vendors.create("HOUSEKEEPING", "JRC Housekeeping", "9848011005", new BigDecimal("4.6"), true);
        vendors.create("PHOTO", "Lens & Light Studio", "9848011006", new BigDecimal("4.9"), false);

        for (String[] d : List.of(new String[]{"WELCOME", "Fresh lime soda", "250"}, new String[]{"STARTER", "Paneer tikka", "120"},
                new String[]{"MAIN", "Gutti vankaya curry", "150"}, new String[]{"RICE", "Hyderabadi veg biryani", "250"},
                new String[]{"BREAD", "Butter naan", "80"}, new String[]{"DESSERT", "Double ka meetha", "100"})) {
            catering.addDish(d[0], d[1], true, BigDecimal.ZERO, Integer.parseInt(d[2]));
        }

        Enquiry e1 = enquiries.create(new EnquiryService.NewEnquiry("Naresh Yadav", "9876500001", null, "Reception",
                today.plusDays(6), 600, EnquirySource.AI_VOICE, null, mandapam.getId(), false, null, null, null));
        enquiries.create(new EnquiryService.NewEnquiry("Kiran Kumar", "9876500002", null, "Wedding",
                today.plusDays(23), 1200, EnquirySource.WHATSAPP, null, lawn.getId(), false, null, null, null));
        enquiries.create(new EnquiryService.NewEnquiry("TechNova Pvt Ltd", "9876500003", "events@technova.example", "Conference",
                today.plusDays(25), 400, EnquirySource.CORPORATE, null, banquet.getId(), true, "TechNova Pvt Ltd", "29AABCT1234K1Z2", null));

        Booking b1 = bookings.confirm(new BookingService.NewBooking(e1.getId(), "Naresh Yadav", "9876500001", null, "Reception",
                mandapam.getId(), null, Slot.EVENING, today.plusDays(6), 1, 1, 0, 600, PackageType.IN_HOUSE,
                List.of(new LineItem("CATERING", "Grand veg menu", new BigDecimal("600"), new BigDecimal("825")),
                        new LineItem("DECOR", "Stage & mandap decor", BigDecimal.ONE, new BigDecimal("85000"))),
                false, null, null));
        payments.recordForBooking(b1.getId(), b1.getTotal().multiply(new BigDecimal("0.50")).setScale(2, java.math.RoundingMode.HALF_UP),
                PaymentMode.UPI, "UPI-DEMO-0001");

        Booking b2 = bookings.confirm(new BookingService.NewBooking(null, "Anusha Varma", "9876500004", null, "Engagement",
                banquet.getId(), null, Slot.FULL_DAY, today.plusDays(13), 1, 0, 0, 250, PackageType.CUSTOM, List.of(),
                false, null, null));
        payments.recordForBooking(b2.getId(), new BigDecimal("50000"), PaymentMode.BANK_TRANSFER, "NEFT-DEMO-0002");

        issues.report("AC", "Mandapam AC unit 3 not cooling", "Kalyana Mandapam", Issue.Priority.HIGH, Issue.Source.STAFF, null, false, null);

        expos.create("Hyderabad Wedding & Lifestyle Expo", lawn.getId(), today.plusDays(90), 3, true, 6, 12, 100, new BigDecimal("45000"));

        valet.checkIn("White Toyota Innova", "TS09EK4471", "A-12", b1.getId());
        valet.checkIn("Grey Hyundai Creta", "AP28CD9012", "B-03", b1.getId());
    }
}
