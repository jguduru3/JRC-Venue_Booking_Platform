import { test } from 'node:test';
import assert from 'node:assert/strict';
import {
  draftFromEnquiry, validateBooking, toBookingRequest, renderBookingForm, renderBookingSheet, canConfirm,
} from '../app/js/views/booking.js';

// GET /api/halls (HallController.HallView)
const halls = [
  { id: 'lawn', name: 'Grand Lawn', capacity: 2000, baseRent: 250000, sections: [] },
  { id: 'mand', name: 'Kalyana Mandapam', capacity: 1000, baseRent: 150000, sections: ['A', 'B'] },
  { id: 'mini', name: 'Mini Banquet', capacity: 300, baseRent: 60000, sections: [] },
];
const enquiry = {
  id: 'e1', customerName: 'Sowmya Reddy', phone: '9876500111', email: 's@example.com', eventType: 'Engagement',
  eventDate: '2027-02-14', guests: 350, stage: 'INTERESTED', hallId: null, corporate: false, companyName: null, gstin: null,
};
// POST /api/bookings/estimate (BookingService.Estimate)
const estimate = {
  pricing: { hallRent: 150000, services: 280000, discount: 22400, taxable: 407600, gst: 73368, total: 480968 },
  schedule: [
    { seq: 1, label: 'Advance (25%)', dueDate: '2026-11-28', amount: 120242 },
    { seq: 2, label: 'Second instalment (50%)', dueDate: '2027-01-15', amount: 240484 },
    { seq: 3, label: 'Balance (25%)', dueDate: '2027-02-11', amount: 120242 },
  ],
  clashes: [], capacity: 1000,
};

test('draft is prefilled from the enquiry and picks the smallest hall that fits the guests', () => {
  const d = draftFromEnquiry(enquiry, halls);
  assert.equal(d.hallId, 'mand'); // 350 guests: Mini Banquet (300) is too small
  assert.equal(d.startDate, '2027-02-14');
  assert.equal(d.guests, 350);
  assert.equal(d.slot, 'FULL_DAY');
  assert.equal(d.days, 1);
  assert.equal(d.packageType, 'IN_HOUSE');
  assert.deepEqual(d.lineItems, [{ code: 'CATERING', description: 'Catering (per plate)', quantity: 350, unitPrice: '' }]);
});

test('the enquiry hall wins when the customer asked for one', () => {
  assert.equal(draftFromEnquiry({ ...enquiry, hallId: 'lawn' }, halls).hallId, 'lawn');
});

test('validation catches what the server would reject', () => {
  const d = { ...draftFromEnquiry(enquiry, halls), startDate: '2026-11-01', days: 0, guests: 0, setupDays: 9,
    lineItems: [{ code: 'CATERING', description: '', quantity: 0, unitPrice: 'x' }] };
  assert.deepEqual(validateBooking(d, '2026-11-28'), {
    startDate: 'The event date is in the past', days: 'Days must be 1 to 30', guests: 'Guests must be at least 1',
    setupDays: 'Setup days must be 0 to 5', lineItems: 'Each service needs a description, a quantity and a price',
  });
  const ok = { ...draftFromEnquiry(enquiry, halls), lineItems: [{ code: 'CATERING', description: 'Veg', quantity: 350, unitPrice: '800' }] };
  assert.deepEqual(validateBooking(ok, '2026-11-28'), {});
});

test('the request carries the enquiry id and customer, with numbers as numbers', () => {
  const d = { ...draftFromEnquiry(enquiry, halls), sectionCode: 'A', lineItems: [{ code: 'CATERING', description: 'Veg', quantity: '350', unitPrice: '800' }] };
  assert.deepEqual(toBookingRequest(d, enquiry), {
    enquiryId: 'e1', customerName: 'Sowmya Reddy', customerPhone: '9876500111', customerEmail: 's@example.com',
    eventType: 'Engagement', hallId: 'mand', sectionCode: 'A', slot: 'FULL_DAY', startDate: '2027-02-14', days: 1,
    setupDays: 0, teardownDays: 0, guests: 350, packageType: 'IN_HOUSE',
    lineItems: [{ code: 'CATERING', description: 'Veg', quantity: 350, unitPrice: 800 }],
    corporate: false, companyName: null, gstin: null,
  });
});

test('form offers sections only for splittable halls', () => {
  const d = draftFromEnquiry(enquiry, halls);
  assert.match(renderBookingForm(enquiry, halls, d, estimate), /data-section="A"/);
  assert.doesNotMatch(renderBookingForm(enquiry, halls, { ...d, hallId: 'lawn' }, estimate), /data-section=/);
});

test('cost summary and schedule come from the server estimate', () => {
  const html = renderBookingForm(enquiry, halls, draftFromEnquiry(enquiry, halls), estimate);
  for (const s of ['₹1,50,000', '₹2,80,000', '−₹22,400', '₹73,368', '₹4,80,968', 'Advance (25%)', '₹1,20,242', '11 Feb']) {
    assert.ok(html.includes(s), `missing ${s}`);
  }
});

test('clashes and over-capacity block confirmation and say why', () => {
  const d = draftFromEnquiry(enquiry, halls);
  const clash = { ...estimate, clashes: [{ kind: 'BOOKING', label: 'Naresh Yadav · Reception', from: '2027-02-14', to: '2027-02-14' }] };
  assert.equal(canConfirm(d, clash), false);
  assert.match(renderBookingForm(enquiry, halls, d, clash), /Not available[\s\S]*Naresh Yadav · Reception/);
  assert.match(renderBookingForm(enquiry, halls, d, clash), /<button[^>]*id="bk-confirm"[^>]*disabled/);
  const small = { ...estimate, capacity: 300 };
  assert.equal(canConfirm(d, small), false);
  assert.match(renderBookingForm(enquiry, halls, d, small), /350 guests is more than this space holds \(300\)/);
  assert.equal(canConfirm(d, estimate), true);
  assert.equal(canConfirm(d, null), false); // no estimate yet
});

test('names are escaped in the form', () => {
  const html = renderBookingForm({ ...enquiry, customerName: '<img src=x>' }, halls, draftFromEnquiry(enquiry, halls), estimate);
  assert.doesNotMatch(html, /<img src=x>/);
});

// GET /api/bookings/{id} (BookingController.SheetView)
const sheet = {
  booking: { id: 'b1', reference: 'BK-00003', customerName: 'Sowmya Reddy', customerPhone: '9876500111', eventType: 'Engagement',
    hallId: 'mand', sectionCode: 'A', slot: 'EVENING', startDate: '2027-02-14', endDate: '2027-02-14', days: 1, setupDays: 1,
    teardownDays: 0, guests: 350, packageType: 'IN_HOUSE', lineItems: [{ code: 'CATERING', description: 'Veg', quantity: 350, unitPrice: 800 }],
    hallRent: 90800, servicesAmount: 280000, discount: 22400, taxableAmount: 348400, gstAmount: 62712, total: 411112, status: 'CONFIRMED' },
  dues: { lines: [{ seq: 1, label: 'Advance (25%)', dueDate: '2026-11-28', amount: 102778, outstanding: 102778, state: 'DUE' },
    { seq: 2, label: 'Second instalment (50%)', dueDate: '2027-01-15', amount: 205556, outstanding: 0, state: 'PAID' }],
    paid: 0, balance: 411112, nextDue: null, overdue: false },
};

test('booking sheet shows reference, space, money and instalment states', () => {
  const html = renderBookingSheet(sheet, halls);
  for (const s of ['BK-00003', 'Sowmya Reddy', 'Kalyana Mandapam · Section A', 'Evening', '1 setup day', '₹4,11,112', 'Advance (25%)', 'Due', 'Paid', 'Confirmed']) {
    assert.ok(html.includes(s), `missing ${s}`);
  }
});

test('booking sheet offers payment and invoice only to finance roles', () => {
  assert.match(renderBookingSheet(sheet, halls, { finance: true }), /data-pay="b1"[\s\S]*data-invoice="b1"/);
  assert.doesNotMatch(renderBookingSheet(sheet, halls, { finance: false }), /data-pay=|data-invoice=/);
  assert.doesNotMatch(renderBookingSheet({ ...sheet, booking: { ...sheet.booking, status: 'CANCELLED' } }, halls, { finance: true }), /data-pay=/);
});
