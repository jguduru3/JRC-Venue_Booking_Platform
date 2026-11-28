package in.betteranalytics.venueops.vendors;

import in.betteranalytics.venueops.bookings.Booking;
import in.betteranalytics.venueops.bookings.BookingConfirmedEvent;
import in.betteranalytics.venueops.bookings.BookingRepository;
import in.betteranalytics.venueops.bookings.PackageType;
import in.betteranalytics.venueops.common.NotFoundException;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
public class VendorService {
    /** Default run-sheet: category, task, days before the event. */
    static final List<Object[]> DEFAULT_TASKS = List.of(
            new Object[]{"CATERING", "Menu tasting with family", 10},
            new Object[]{"DECOR", "Mandap & stage design sign-off", 7},
            new Object[]{"AV", "Sound, lights and LED check", 1},
            new Object[]{"HOUSEKEEPING", "Hall cleaning and setup", 1});

    private final VendorRepository vendors;
    private final VendorTaskRepository tasks;
    private final BookingRepository bookings;
    private final Clock clock;

    public VendorService(VendorRepository vendors, VendorTaskRepository tasks, BookingRepository bookings, Clock clock) {
        this.vendors = vendors;
        this.tasks = tasks;
        this.bookings = bookings;
        this.clock = clock;
    }

    @EventListener
    public void onBookingConfirmed(BookingConfirmedEvent e) {
        Booking b = bookings.findById(e.bookingId()).orElseThrow();
        LocalDate today = LocalDate.now(clock);
        for (Object[] t : DEFAULT_TASKS) {
            String category = (String) t[0];
            UUID vendorId = b.getPackageType() == PackageType.IN_HOUSE
                    ? vendors.findFirstByCategoryAndInHouseTrueAndActiveTrue(category).map(Vendor::getId).orElse(null)
                    : null;
            LocalDate due = b.getStartDate().minusDays((Integer) t[2]);
            tasks.save(new VendorTask(b.getId(), vendorId, (String) t[1], due.isBefore(today) ? today : due));
        }
    }

    @Transactional
    public Vendor create(String category, String name, String phone, BigDecimal rating, boolean inHouse) {
        return vendors.save(new Vendor(category.toUpperCase(), name, phone, rating, inHouse));
    }

    @Transactional
    public Vendor update(UUID id, String name, String phone, BigDecimal rating, Boolean listed, Boolean active) {
        Vendor v = vendors.findById(id).orElseThrow(() -> new NotFoundException("Vendor", id));
        if (name != null) v.setName(name);
        if (phone != null) v.setPhone(phone);
        if (rating != null) v.setRating(rating);
        if (listed != null) v.setListed(listed);
        if (active != null) v.setActive(active);
        return v;
    }

    @Transactional(readOnly = true)
    public List<Vendor> list(boolean listedOnly) {
        return listedOnly ? vendors.findByActiveTrueAndListedTrueOrderByCategoryAscNameAsc()
                : vendors.findByActiveTrueOrderByCategoryAscNameAsc();
    }

    @Transactional
    public VendorTask addTask(UUID bookingId, UUID vendorId, String task, LocalDate due) {
        bookings.findById(bookingId).orElseThrow(() -> new NotFoundException("Booking", bookingId));
        if (vendorId != null) vendors.findById(vendorId).orElseThrow(() -> new NotFoundException("Vendor", vendorId));
        return tasks.save(new VendorTask(bookingId, vendorId, task, due));
    }

    @Transactional
    public VendorTask setTaskStatus(UUID taskId, VendorTask.Status status, UUID vendorId) {
        VendorTask t = tasks.findById(taskId).orElseThrow(() -> new NotFoundException("Task", taskId));
        t.setStatus(status);
        if (vendorId != null) t.setVendorId(vendorId);
        return t;
    }

    @Transactional(readOnly = true)
    public List<VendorTask> tasks(UUID bookingId) {
        return tasks.findByBookingIdOrderByDueDateAsc(bookingId);
    }

    /** Percentage of a booking's vendor tasks that are done. */
    @Transactional(readOnly = true)
    public int readiness(UUID bookingId) {
        List<VendorTask> ts = tasks.findByBookingIdOrderByDueDateAsc(bookingId);
        if (ts.isEmpty()) return 0;
        long done = ts.stream().filter(t -> t.getStatus() == VendorTask.Status.DONE).count();
        return (int) Math.round(done * 100.0 / ts.size());
    }

    @Transactional(readOnly = true)
    public long openTasks() {
        return tasks.countByStatusNot(VendorTask.Status.DONE);
    }
}
