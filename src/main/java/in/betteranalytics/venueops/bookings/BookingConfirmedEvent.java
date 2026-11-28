package in.betteranalytics.venueops.bookings;

import java.util.UUID;

/** Published inside the confirming transaction; vendors and catering react to it. */
public record BookingConfirmedEvent(UUID bookingId) {}
