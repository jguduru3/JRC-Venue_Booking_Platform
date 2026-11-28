# Gap analysis: approved UI (`frontend/demo.html`) vs backend

Date: 2026-11-28. Source: a line-by-line read of the prototype JS and the Spring Boot code. The backend compiles
and its 20 unit tests pass; the integration suite has not been run yet.

Legend: ✅ covered · 🟡 partial · ❌ missing · ⚠️ prototype and backend disagree

## 1. Business rules where prototype and backend disagree (decide which is correct)

**Resolved 2026-11-28:** cancellation tiers, payment schedule (percentages and due days), half-day / section /
setup-day rent factors (with ₹100 rounding) and the in-house discount are now per-venue settings
(`GET/PUT /api/settings/policy`, owner-only write, audited) with the approved UI's numbers as defaults. Each booking
stores the rules it was sold under (`bookings.policy`), so a later policy change never alters an agreed refund.
Bookings made before migration V6 fall back to the venue's current rules. Still open below: Afternoon slot,
catering, utilities, expo, deposits, quotations, document numbers.

| Rule | Prototype (approved UI) | Backend today | Code |
|---|---|---|---|
| Cancellation refund of amount paid | ≥60 days 90% · 30–59 days 50% · 7–29 days 25% · under 7 days 0%; deposit refunded; credit note `CN` | ≥60 days 75% · 30–59 days 50% · under 30 days 0%; no credit note | `bookings/CancellationPolicy.java` |
| Balance instalment due | event −3 days | event −7 days | `bookings/PaymentSchedule.java:22` |
| Half-day / section / setup-day pricing | half-day 60%, one section 55%, setup and teardown days 50% | not priced (rent × days) | `bookings/PricingService.java:20` |
| Slots | Morning · Afternoon · Evening · Full day, custom block times | FULL_DAY, MORNING, EVENING | `halls/Slot.java` |
| Catering headcount lock | event −4 days, fully locked | event −3 days, only decreases blocked | `catering/CateringService.java:61,97` |
| Catering value and kitchen sheet | × number of days; 12 dishes included, +₹35 per extra | not × days; per-dish extra price | `catering/CateringService.java:141-150` |
| Utilities | ₹12/kWh + generator ₹2800/hour, billed with GST | rate per request, no generator, not billed | `corporate/CorporateService.java:113` |
| Expo stall price | by type: Premium 45k · Standard 30k · Island 38k; power ₹1500/kW billed | one price per expo; power not billed | `expo/ExpoService.java` |
| Security deposit | per-hall default 50k/30k/15k/10k/5k; due → held → refunded; itemised deductions; refund only after the event | amount supplied by caller; held → settled; one number | `corporate/CorporateService.java:86` |
| Quotations | every lead; versioned, older ones "superseded"; accepting confirms the booking | corporate-plan only; no versions; accepting does nothing | `corporate/*` |
| Document numbers | `JRC/26-27/0037`, `JRC/Q/26-27/…`, `PAY-1041` | `JRC/2026-27/0001`, `RCPT/2026-27/00001` | `payments/InvoiceService.java:45` |

Matches: GST 18% with CGST/SGST vs IGST split, 25/50/balance schedule percentages, 8% in-house discount, catering
90% minimum, tasting at −10 days, 15-day quote validity, valet states.

## 2. Security and privacy defects

- `/api/halls/**` has no role restriction, so a CUSTOMER token can read availability, which includes other customers'
  names (`security/SecurityConfig.java:48`, `bookings/AvailabilityService.java:38`).
- Date blocks: no clash check against confirmed events and no ownership check on removal; the UI rule is "only admin
  may block over a confirmed event, a manager removes only their own blocks" (`halls/HallService.java:65-77`).
- Payments controller is OWNER/MANAGER/ACCOUNTS only; the UI lets coordinators record payments. Decide which is right.

## 3. Missing backend features the UI needs

- **Bookings:** modify a confirmed booking (schedule, guests, services); breakout rooms; equipment add-ons with stock;
  corporate PO/contact/billing address; estimate for a lead before confirmation; refund preview; credit notes.
- **Calendar:** month view in one call (blocks + bookings + lead holds); list blocks; block reasons, notes, times;
  muhurtham dates per tenant; equipment availability.
- **Enquiries:** rooms, catering/decor preference, days, slot, section; "Customer app" source; transcript; per-staff
  conversion.
- **Vendors & staff:** vendor packages/tiers and prices; per-service auto-tasks with the UI's offsets; staff on-duty;
  event staffing (coordinator, supervisor, housekeeping, electrician, valet lead).
- **Maintenance:** VERIFIED state, notes, fixed area list, auto-assign, issues-by-area and recurrence stats.
- **Expo:** stall types, fascia name, contact, one exhibitor with many stalls on one invoice, setup day.
- **Delegates:** per-day check-in, event capacity, pass types with fees, public self-registration, search.
- **Catering:** read a menu's dishes, list menus, reopen, headcount → booking guests sync, units (L/kg/pcs).
- **Valet:** drivers roster and on-duty, auto-assign, zones and capacity, slot/colour/photo, per-driver stats.
- **Customer app:** booking request with availability + estimate, vendor change, my reports, vendor task status,
  customer invoice, phone OTP login.
- **Reports:** by hall, by event type, weekday/weekend occupancy, profit (owner only), weekly enquiry series,
  per-hall utilisation, email monthly report.
- **Settings:** editable tariffs, deposits, pricing factors, cancellation policy per tenant.
- **Global search.**

## 4. Front end

**Progress 2026-11-28:** `frontend/app/` replaces the in-memory demo for sign-in (local dev tokens), Today, Enquiries
and Lead follow-up, using the approved CSS and the demo's final rail/top-bar/tab-bar navigation. The Today trend now
uses real weekly counts (`enquiriesPerWeek`). Booking confirmation from a lead now uses `POST /api/bookings/estimate` (server-side price, schedule, clashes,
capacity; the old client-supplied-rent `/price` endpoint is gone) and opens the booking sheet. Still to wire: calendar, payments and
the remaining modules; Identity Platform sign-in; Telugu strings.

The prototype runs entirely on in-memory state `S`. `frontend/api.js` wraps 32 endpoints; the UI needs about 60 more
that already exist (corporate, vendors CRUD, issues lifecycle, valet, expo, delegates, catering, portal, admin),
plus everything in section 3. Demo-only parts to replace: role switcher (real login), AI/WhatsApp simulators (webhook),
fake QR URLs, simulated scans, sample photos (signed upload), "UPI (demo)" (payment gateway), "sent on WhatsApp"
toasts (notification gateway), random report data, hard-coded staff/drivers/muhurtham dates and company address.
