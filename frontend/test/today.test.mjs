import { test } from 'node:test';
import assert from 'node:assert/strict';
import { renderToday, quickActions } from '../app/js/views/today.js';

// Shape of GET /api/reports/today (ReportService.Today).
function todayData(over = {}) {
  return {
    date: '2026-11-28',
    nextEvent: {
      bookingId: 'b1', reference: 'BK-00001', customerName: 'Naresh Yadav', eventType: 'Reception', date: '2026-12-04',
      days: 1, hallName: 'Kalyana Mandapam', guests: 600, total: 806648.0, paidPct: 50, readinessPct: 25,
      nextDue: { seq: 2, label: 'Second instalment (50%)', dueDate: '2026-11-28', amount: 403324.0, outstanding: 201662.0, state: 'DUE' },
    },
    kpis: { confirmedNext90: 877448.0, confirmedNext90Count: 2, collectedThisMonth: 453324.0, paymentsThisMonth: 2,
      outstanding: 424124.0, overdueInstalments: 1, occupancy30Pct: 3, busyHallDays30: 3, newEnquiries7d: 3, overdueFollowUps: 0 },
    attention: [{ kind: 'FOLLOW_UP', title: 'Kiran Kumar', subtitle: 'Follow-up overdue · Ravi', action: 'CALL', refId: 'e9' }],
    hallsToday: [
      { hallId: 'h1', hallName: 'Grand Lawn', capacity: 2000, free: true, occupancies: [] },
      { hallId: 'h2', hallName: 'Mini Banquet', capacity: 300, free: false,
        occupancies: [{ kind: 'BOOKING', refId: 'b2', label: 'Anusha Varma · Birthday', hallId: 'h2', slot: 'EVENING', from: '2026-11-28', to: '2026-11-28' }] },
    ],
    upcoming: [{ bookingId: 'b2', reference: 'BK-00002', customerName: 'Anusha Varma', eventType: 'Birthday', date: '2026-12-11',
      hallName: 'Mini Banquet', guests: 120, total: 70800.0, paidPct: 70, corporate: true }],
    pipeline: { NEW: 2, CONTACTED: 1, FOLLOW_UP: 0, INTERESTED: 0, WON: 1, LOST: 0 },
    enquiriesPerWeek: Array.from({ length: 12 }, (_, i) => ({ weekStart: `2026-09-${String(i + 1).padStart(2, '0')}`, count: i % 3 })),
    ...over,
  };
}
const owner = { name: 'Prasad Rao', roles: ['OWNER'] };
const at7pm = new Date(2026, 10, 28, 19, 0);

test('greets the signed-in user and shows the server date', () => {
  const html = renderToday(todayData(), owner, at7pm);
  assert.match(html, /Good evening, <em>Prasad Rao<\/em>/);
  assert.match(html, /Saturday, 28 November/);
});

test('hero shows the next event with real money, readiness and next instalment', () => {
  const html = renderToday(todayData(), owner, at7pm);
  assert.match(html, /Naresh Yadav/);
  assert.match(html, /in 6 days/);
  assert.match(html, /Kalyana Mandapam/);
  assert.match(html, /₹8,06,648/);
  assert.match(html, /<b>25%<\/b>/);
  assert.match(html, /<b>50%<\/b>/);
  assert.match(html, /Next ₹2,01,662 · 28 Nov/); // what is still outstanding on that instalment
});

test('says so when there are no upcoming events', () => {
  assert.match(renderToday(todayData({ nextEvent: null, upcoming: [] }), owner, at7pm), /No upcoming events/);
});

test('KPIs come from the API and flag overdue items', () => {
  const html = renderToday(todayData(), owner, at7pm);
  assert.match(html, /₹8,77,448/);
  assert.match(html, /2 events/);
  assert.match(html, /₹4,53,324/);
  assert.match(html, /₹4,24,124/);
  assert.match(html, /class="dl bad">1 overdue/);
  assert.match(html, /3%/);
  assert.match(html, /All followed up/);
});

test('attention items get an action label; empty list says all clear', () => {
  assert.match(renderToday(todayData(), owner, at7pm), /Kiran Kumar[\s\S]*>Call</);
  assert.match(renderToday(todayData({ attention: [] }), owner, at7pm), /All clear/);
});

test('halls today show free or in use with the occupant', () => {
  const html = renderToday(todayData(), owner, at7pm);
  assert.match(html, /Free<\/span>\s*<b>Grand Lawn/);
  assert.match(html, /In use[\s\S]*Mini Banquet[\s\S]*Anusha Varma · Birthday/);
});

test('pipeline counts stages and conversion', () => {
  const html = renderToday(todayData(), owner, at7pm);
  assert.match(html, /3 open enquiries/);
  assert.match(html, /conversion <b>25%<\/b>/); // 1 won of 4 total
});

test('weekly trend plots the twelve real weeks', () => {
  const html = renderToday(todayData(), owner, at7pm);
  const pts = html.match(/data-points="([^"]+)"/)[1].split(' ');
  assert.equal(pts.length, 12);
});

test('a brand-new venue with no enquiries still draws a valid chart', () => {
  const zero = todayData({ enquiriesPerWeek: Array.from({ length: 12 }, (_, i) => ({ weekStart: '2026-09-01', count: 0 })) });
  assert.doesNotMatch(renderToday(zero, owner, at7pm), /NaN|Infinity/);
});

test('everything from the server is escaped', () => {
  const evil = '<script>alert(1)</script>';
  const d = todayData();
  d.nextEvent.customerName = evil;
  d.attention[0].title = evil;
  d.hallsToday[0].hallName = evil;
  d.upcoming[0].customerName = evil;
  const html = renderToday(d, { name: evil, roles: ['OWNER'] }, at7pm);
  assert.doesNotMatch(html, /<script>/);
});

test('no demo-only controls survive', () => {
  const html = renderToday(todayData(), owner, at7pm);
  assert.doesNotMatch(html, /setRole|Restart demo|Signed in as|simulate/i);
});

test('quick actions follow what the role may do', () => {
  assert.ok(quickActions(['OWNER']).some(a => a.id === 'enquiry'));
  assert.ok(!quickActions(['ACCOUNTS']).some(a => a.id === 'enquiry'));
  assert.ok(quickActions(['ACCOUNTS']).some(a => a.id === 'payment'));
  assert.ok(!quickActions(['COORDINATOR']).some(a => a.id === 'block'));
});
