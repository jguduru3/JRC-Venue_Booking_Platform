package in.betteranalytics.venueops.halls;

import in.betteranalytics.venueops.audit.AuditService;
import in.betteranalytics.venueops.bookings.AvailabilityService;
import in.betteranalytics.venueops.bookings.Occupancy;
import in.betteranalytics.venueops.common.BusinessException;
import in.betteranalytics.venueops.common.NotFoundException;
import in.betteranalytics.venueops.security.CurrentUser;
import in.betteranalytics.venueops.security.Roles;
import in.betteranalytics.venueops.tenancy.CurrentTenant;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
public class HallService {
    private final HallRepository halls;
    private final DateBlockRepository blocks;
    private final CurrentTenant currentTenant;
    private final AuditService audit;
    private final AvailabilityService availability;

    public HallService(HallRepository halls, DateBlockRepository blocks, CurrentTenant currentTenant, AuditService audit,
                       AvailabilityService availability) {
        this.halls = halls;
        this.blocks = blocks;
        this.currentTenant = currentTenant;
        this.audit = audit;
        this.availability = availability;
    }

    @Transactional(readOnly = true)
    public List<Hall> list() {
        return halls.findByActiveTrueOrderBySortOrderAsc();
    }

    @Transactional(readOnly = true)
    public Hall get(UUID id) {
        return halls.findById(id).orElseThrow(() -> new NotFoundException("Hall", id));
    }

    @Transactional
    public Hall create(String name, int capacity, BigDecimal baseRent, String sectionCodes) {
        int max = currentTenant.get().getPlan().maxHalls;
        if (halls.countByActiveTrue() >= max) {
            throw new BusinessException("PLAN_LIMIT_HALLS", "Your plan allows " + max + " halls. Upgrade to add more.");
        }
        Hall h = halls.save(new Hall(name, capacity, baseRent, sectionCodes, (int) halls.count()));
        audit.record("HALL_CREATED", "Hall", h.getId(), name);
        return h;
    }

    @Transactional
    public Hall update(UUID id, String name, Integer capacity, BigDecimal baseRent, String sectionCodes) {
        Hall h = get(id);
        if (name != null) h.setName(name);
        if (capacity != null) h.setCapacity(capacity);
        if (baseRent != null) {
            audit.record("HALL_RENT_CHANGED", "Hall", id, h.getBaseRent() + " -> " + baseRent);
            h.setBaseRent(baseRent);
        }
        if (sectionCodes != null) h.setSectionCodes(sectionCodes.isBlank() ? null : sectionCodes);
        return h;
    }

    /**
     * Only the owner may block over a confirmed event (the override is audited); anyone else gets a clash error.
     */
    @Transactional
    public DateBlock block(UUID hallId, LocalDate date, Slot slot, String reason) {
        get(hallId);
        List<Occupancy> events = availability.clashes(
                        new Occupancy("BLOCK", null, null, hallId, null, slot, date, date), null).stream()
                .filter(o -> "BOOKING".equals(o.kind())).toList();
        if (!events.isEmpty() && !CurrentUser.hasRole(Roles.OWNER)) {
            throw new BusinessException("BLOCK_OVER_CONFIRMED_EVENT",
                    "A confirmed event is on this hall and slot. Only the owner can block over it.");
        }
        DateBlock b = blocks.save(new DateBlock(hallId, date, slot, reason, CurrentUser.name(),
                CurrentUser.subject().orElse(null)));
        audit.record(events.isEmpty() ? "DATE_BLOCKED" : "DATE_BLOCKED_OVER_EVENT", "Hall", hallId,
                date + " " + slot + " " + (reason == null ? "" : reason));
        return b;
    }

    /** Owners remove any block; managers only the blocks they created. */
    @Transactional
    public void unblock(UUID blockId) {
        DateBlock b = blocks.findById(blockId).orElseThrow(() -> new NotFoundException("Block", blockId));
        if (!CurrentUser.hasRole(Roles.OWNER) && !b.createdBy(CurrentUser.subject().orElse(null))) {
            throw new AccessDeniedException("Only the owner or the person who created this block can remove it.");
        }
        blocks.delete(b);
        audit.record("DATE_UNBLOCKED", "Hall", b.getHallId(), b.getBlockDate().toString());
    }
}
