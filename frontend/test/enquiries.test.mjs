import { test } from 'node:test';
import assert from 'node:assert/strict';
import {
  filterEnquiries, renderEnquiryTable, validateEnquiry, toCreateRequest, renderBoard, isOverdue, SOURCES,
} from '../app/js/views/enquiries.js';

// Shape of EnquiryController.EnquiryView.
const e = (over) => ({
  id: 'e1', customerName: 'Kiran Kumar', phone: '9876500002', email: null, eventType: 'Wedding', eventDate: '2027-01-20',
  guests: 800, source: 'PHONE', stage: 'NEW', owner: 'Ravi', followUpOn: '2026-11-28', hallId: null, corporate: false,
  companyName: null, gstin: null, notes: null, lostReason: null, bookingId: null, createdAt: '2026-11-27T10:00:00Z', ...over,
});
const list = [
  e({ id: 'e1' }),
  e({ id: 'e2', customerName: 'TechNova Pvt Ltd', phone: '9876500003', source: 'WHATSAPP', createdAt: '2026-11-28T09:00:00Z' }),
  e({ id: 'e3', customerName: 'Lakshmi', phone: '9000011111', source: 'AI_VOICE', createdAt: '2026-11-20T09:00:00Z' }),
];

test('filters by source and by name or phone, newest first', () => {
  assert.deepEqual(filterEnquiries(list, {}).map(x => x.id), ['e2', 'e1', 'e3']);
  assert.deepEqual(filterEnquiries(list, { source: 'WHATSAPP' }).map(x => x.id), ['e2']);
  assert.deepEqual(filterEnquiries(list, { q: 'kiran' }).map(x => x.id), ['e1']);
  assert.deepEqual(filterEnquiries(list, { q: '90000' }).map(x => x.id), ['e3']);
});

test('source filter offers every backend source with readable labels', () => {
  assert.deepEqual(SOURCES.map(s => s.value),
    ['WALK_IN', 'PHONE', 'AI_VOICE', 'WHATSAPP', 'INSTAGRAM', 'WEBSITE', 'REFERRAL', 'CORPORATE']);
  assert.equal(SOURCES.find(s => s.value === 'AI_VOICE').label, 'AI voice');
});

test('table shows stage chips and escapes names', () => {
  const html = renderEnquiryTable([e({ customerName: '<b>x</b>', stage: 'WON' })]);
  assert.match(html, /&lt;b&gt;x&lt;\/b&gt;/);
  assert.match(html, /chip good">Won/);
  assert.match(renderEnquiryTable([]), /No enquiries/);
});

test('validation mirrors the server rules', () => {
  assert.deepEqual(validateEnquiry({ customerName: '', phone: '12', eventType: '', guests: '-5', source: '' }), {
    customerName: 'Name is required', phone: 'Enter a 10 to 15 digit phone number', eventType: 'Event type is required',
    guests: 'Guests must be a positive number', source: 'Choose where the enquiry came from',
  });
  assert.deepEqual(validateEnquiry({ customerName: 'A', phone: '+91 98765 00001', eventType: 'Wedding', guests: '', source: 'PHONE' }), {});
});

test('form values become the API request', () => {
  assert.deepEqual(toCreateRequest({ customerName: ' Kiran ', phone: '9876500002', eventType: 'Wedding', eventDate: '2027-01-20',
    guests: '800', source: 'PHONE', owner: '', notes: '' }), {
    customerName: 'Kiran', phone: '9876500002', eventType: 'Wedding', eventDate: '2027-01-20', guests: 800, source: 'PHONE',
    owner: null, notes: null, corporate: false,
  });
});

test('an open enquiry is overdue only when its follow-up date has passed', () => {
  assert.equal(isOverdue(e({ followUpOn: '2026-11-27' }), '2026-11-28'), true);
  assert.equal(isOverdue(e({ followUpOn: '2026-11-28' }), '2026-11-28'), false);
  assert.equal(isOverdue(e({ followUpOn: '2026-11-01', stage: 'WON' }), '2026-11-28'), false);
});

test('follow-up board: columns per stage, overdue flagged, actions only on open leads', () => {
  const board = renderBoard([
    e({ id: 'a', stage: 'NEW', followUpOn: '2026-11-20' }),
    e({ id: 'b', stage: 'INTERESTED' }),
    e({ id: 'c', stage: 'WON' }),
  ], '2026-11-28');
  for (const col of ['New', 'Contacted', 'Follow-up', 'Interested', 'Won', 'Lost']) assert.match(board, new RegExp(`<h4>${col}`));
  assert.match(board, /class="lead overdue" data-id="a"/);
  assert.match(board, /data-act="advance" data-id="a"/);
  // The server only reaches WON through a booking, so an interested lead offers "Confirm booking" instead of Next.
  assert.doesNotMatch(board, /data-act="advance" data-id="b"/);
  assert.match(board, /data-act="book" data-id="b"/);
  assert.doesNotMatch(board, /data-act="[a-z]+" data-id="c"/);
});
