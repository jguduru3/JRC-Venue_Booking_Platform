package in.betteranalytics.venueops.catering;

import in.betteranalytics.venueops.bookings.Booking;
import in.betteranalytics.venueops.bookings.BookingConfirmedEvent;
import in.betteranalytics.venueops.bookings.BookingRepository;
import in.betteranalytics.venueops.bookings.PackageType;
import in.betteranalytics.venueops.common.BusinessException;
import in.betteranalytics.venueops.common.LineItem;
import in.betteranalytics.venueops.common.NotFoundException;
import in.betteranalytics.venueops.integration.Notification;
import in.betteranalytics.venueops.integration.NotificationGateway;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class CateringService {
    /** Minimum plates billed = 90% of the booked guest count. */
    static final int MIN_BILLED_PCT = 90;
    /** Kitchen cooks 5% over the billed count. */
    static final BigDecimal KITCHEN_BUFFER = new BigDecimal("1.05");

    private final DishRepository dishes;
    private final MenuRepository menus;
    private final MenuItemRepository items;
    private final BookingRepository bookings;
    private final NotificationGateway notify;
    private final Clock clock;

    public CateringService(DishRepository dishes, MenuRepository menus, MenuItemRepository items,
                           BookingRepository bookings, NotificationGateway notify, Clock clock) {
        this.dishes = dishes;
        this.menus = menus;
        this.items = items;
        this.bookings = bookings;
        this.notify = notify;
        this.clock = clock;
    }

    /** In-house bookings get a draft menu priced from the booking's CATERING line, if any. */
    @EventListener
    public void onBookingConfirmed(BookingConfirmedEvent e) {
        Booking b = bookings.findById(e.bookingId()).orElseThrow();
        if (b.getPackageType() != PackageType.IN_HOUSE) return;
        BigDecimal plate = b.getLineItems().stream().filter(l -> "CATERING".equalsIgnoreCase(l.code()))
                .map(LineItem::unitPrice).findFirst().orElse(BigDecimal.ZERO);
        createMenu(b, plate);
    }

    private Menu createMenu(Booking b, BigDecimal pricePerPlate) {
        return menus.findByBookingId(b.getId()).orElseGet(() -> menus.save(new Menu(b.getId(), b.getGuests(), pricePerPlate,
                b.getStartDate().minusDays(10), b.getStartDate().minusDays(3))));
    }

    @Transactional
    public Menu menuFor(UUID bookingId, BigDecimal pricePerPlate) {
        Booking b = bookings.findById(bookingId).orElseThrow(() -> new NotFoundException("Booking", bookingId));
        return createMenu(b, pricePerPlate == null ? BigDecimal.ZERO : pricePerPlate);
    }

    @Transactional
    public Dish addDish(String course, String name, boolean veg, BigDecimal extraPrice, int portionGrams) {
        return dishes.save(new Dish(course.toUpperCase(), name, veg, extraPrice == null ? BigDecimal.ZERO : extraPrice, portionGrams));
    }

    @Transactional(readOnly = true)
    public List<Dish> dishes() {
        return dishes.findAllByOrderByCourseAscNameAsc();
    }

    @Transactional
    public Menu setDishes(UUID menuId, List<UUID> dishIds) {
        Menu m = menu(menuId);
        requireEditable(m);
        items.deleteByMenuId(menuId);
        items.flush();
        for (UUID d : dishIds) {
            dishes.findById(d).orElseThrow(() -> new NotFoundException("Dish", d));
            items.save(new MenuItem(menuId, d));
        }
        return m;
    }

    @Transactional
    public Menu setCounts(UUID menuId, int headcount, int jain, int noOnionGarlic, int diabetic) {
        Menu m = menu(menuId);
        requireEditable(m);
        if (m.getHeadcountDeadline() != null && LocalDate.now(clock).isAfter(m.getHeadcountDeadline())
                && headcount < m.getHeadcount()) {
            throw new BusinessException("HEADCOUNT_LOCKED", "Headcount can only increase after " + m.getHeadcountDeadline());
        }
        if (jain + noOnionGarlic + diabetic > headcount) throw new IllegalArgumentException("Special meals exceed headcount");
        m.setHeadcount(headcount);
        m.setJainCount(jain);
        m.setNoOnionGarlicCount(noOnionGarlic);
        m.setDiabeticCount(diabetic);
        return m;
    }

    @Transactional
    public Menu advance(UUID menuId) {
        Menu m = menu(menuId);
        Menu.Status next = switch (m.getStatus()) {
            case DRAFT -> Menu.Status.TASTING;
            case TASTING -> Menu.Status.APPROVED;
            case APPROVED -> Menu.Status.SENT_TO_KITCHEN;
            case SENT_TO_KITCHEN -> throw new BusinessException("MENU_FINAL", "Menu already sent to kitchen");
        };
        if (next == Menu.Status.SENT_TO_KITCHEN && items.findByMenuId(menuId).isEmpty()) {
            throw new BusinessException("MENU_EMPTY", "Add dishes before sending to the kitchen");
        }
        m.setStatus(next);
        if (next == Menu.Status.APPROVED) {
            Booking b = bookings.findById(m.getBookingId()).orElseThrow();
            notify.send(new Notification(Notification.Channel.WHATSAPP, b.getCustomerPhone(), "menu_approved",
                    Map.of("ref", b.getReference(), "plates", String.valueOf(billedPlates(m, b)))));
        }
        return m;
    }

    public record KitchenLine(String course, String dish, boolean veg, BigDecimal quantityKg) {}

    public record KitchenSheet(UUID menuId, String bookingRef, LocalDate eventDate, int headcount, int billedPlates,
                               int jain, int noOnionGarlic, int diabetic, BigDecimal pricePerPlate,
                               BigDecimal cateringValue, Menu.Status status, List<KitchenLine> lines) {}

    @Transactional(readOnly = true)
    public KitchenSheet sheet(UUID menuId) {
        Menu m = menu(menuId);
        Booking b = bookings.findById(m.getBookingId()).orElseThrow();
        int billed = billedPlates(m, b);
        BigDecimal cookFor = BigDecimal.valueOf(billed).multiply(KITCHEN_BUFFER);
        BigDecimal extras = BigDecimal.ZERO;
        List<KitchenLine> lines = new ArrayList<>();
        for (MenuItem i : items.findByMenuId(menuId)) {
            Dish d = dishes.findById(i.getDishId()).orElseThrow();
            BigDecimal kg = cookFor.multiply(BigDecimal.valueOf(d.getPortionGrams())).divide(BigDecimal.valueOf(1000), 1, RoundingMode.UP);
            lines.add(new KitchenLine(d.getCourse(), d.getName(), d.isVeg(), kg));
            extras = extras.add(d.getExtraPrice());
        }
        BigDecimal value = m.getPricePerPlate().add(extras).multiply(BigDecimal.valueOf(billed)).setScale(2, RoundingMode.HALF_UP);
        return new KitchenSheet(menuId, b.getReference(), b.getStartDate(), m.getHeadcount(), billed, m.getJainCount(),
                m.getNoOnionGarlicCount(), m.getDiabeticCount(), m.getPricePerPlate(), value, m.getStatus(), lines);
    }

    static int billedPlates(Menu m, Booking b) {
        int minimum = (int) Math.ceil(b.getGuests() * MIN_BILLED_PCT / 100.0);
        return Math.max(m.getHeadcount(), minimum);
    }

    private Menu menu(UUID id) {
        return menus.findById(id).orElseThrow(() -> new NotFoundException("Menu", id));
    }

    private static void requireEditable(Menu m) {
        if (m.getStatus() == Menu.Status.SENT_TO_KITCHEN) throw new BusinessException("MENU_FINAL", "Menu already sent to kitchen");
    }
}
