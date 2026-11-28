import { test } from 'node:test';
import assert from 'node:assert/strict';
import { VenueOps, ApiError } from '../app/js/api.js';

function fakeFetch(responses) {
  const calls = [];
  const fn = async (url, init) => {
    calls.push({ url, init });
    const r = responses.shift();
    return {
      ok: r.status < 400, status: r.status, statusText: r.statusText || '',
      json: async () => { if (r.body === undefined) throw new Error('no body'); return r.body; },
    };
  };
  fn.calls = calls;
  return fn;
}

test('sends the bearer token and JSON body to the base URL', async () => {
  const f = fakeFetch([{ status: 201, body: { id: 'e1' } }]);
  const api = new VenueOps('/base/', () => 'tok', { fetch: f });
  const r = await api.createEnquiry({ customerName: 'A' });
  assert.deepEqual(r, { id: 'e1' });
  assert.equal(f.calls[0].url, '/base/api/enquiries');
  assert.equal(f.calls[0].init.method, 'POST');
  assert.equal(f.calls[0].init.headers.Authorization, 'Bearer tok');
  assert.equal(f.calls[0].init.body, JSON.stringify({ customerName: 'A' }));
});

test('turns problem responses into ApiError with the server code and message', async () => {
  const api = new VenueOps('', () => 'tok', { fetch: fakeFetch([{ status: 409, body: { code: 'DATE_CLASH', detail: 'Hall taken' } }]) });
  await assert.rejects(api.advance('e1'), e => e instanceof ApiError && e.status === 409 && e.code === 'DATE_CLASH' && e.message === 'Hall taken');
});

test('a 401 signs the user out through the callback', async () => {
  let signedOut = false;
  const api = new VenueOps('', () => 'tok', { fetch: fakeFetch([{ status: 401 }]), onUnauthorized: () => { signedOut = true; } });
  await assert.rejects(api.today(), e => e.status === 401);
  assert.equal(signedOut, true);
});

test('204 responses resolve to null', async () => {
  const api = new VenueOps('', () => 'tok', { fetch: fakeFetch([{ status: 204 }]) });
  assert.equal(await api.logCall('e1', 'Called'), null);
});

test('query values are URL-encoded', async () => {
  const f = fakeFetch([{ status: 200, body: [] }]);
  await new VenueOps('', () => 'tok', { fetch: f }).enquiries('FOLLOW UP&x');
  assert.equal(f.calls[0].url, '/api/enquiries?stage=FOLLOW%20UP%26x');
});

test('enquiry lifecycle endpoints', async () => {
  const f = fakeFetch([{ status: 200, body: {} }, { status: 200, body: [] }, { status: 200, body: {} }, { status: 200, body: {} }]);
  const api = new VenueOps('', () => 'tok', { fetch: f });
  await api.enquiry('e1');
  await api.history('e1');
  await api.markLost('e1', 'Budget');
  await api.scheduleFollowUp('e1', '2026-12-01');
  assert.deepEqual(f.calls.map(c => `${c.init.method} ${c.url}`), [
    'GET /api/enquiries/e1', 'GET /api/enquiries/e1/history', 'POST /api/enquiries/e1/lost', 'POST /api/enquiries/e1/follow-up']);
  assert.equal(f.calls[2].init.body, JSON.stringify({ reason: 'Budget' }));
  assert.equal(f.calls[3].init.body, JSON.stringify({ date: '2026-12-01' }));
});

test('booking estimate and confirmation endpoints', async () => {
  const f = fakeFetch([{ status: 200, body: { clashes: [] } }, { status: 201, body: { id: 'b1' } }]);
  const api = new VenueOps('', () => 'tok', { fetch: f });
  await api.estimate({ hallId: 'h' });
  await api.confirmBooking({ hallId: 'h' });
  assert.deepEqual(f.calls.map(c => `${c.init.method} ${c.url}`), ['POST /api/bookings/estimate', 'POST /api/bookings']);
});

test('payment and invoice endpoints', async () => {
  const f = fakeFetch(Array.from({ length: 5 }, () => ({ status: 200, body: {} })));
  const api = new VenueOps('', () => 'tok', { fetch: f });
  await api.outstanding();
  await api.payments('2026-11-01', '2026-11-28');
  await api.recordPayment('b1', { amount: 100, mode: 'CASH', reference: null });
  await api.issueInvoice('b1');
  await api.invoice('i1');
  assert.deepEqual(f.calls.map(c => `${c.init.method} ${c.url}`), [
    'GET /api/payments/outstanding', 'GET /api/payments?from=2026-11-01&to=2026-11-28', 'POST /api/bookings/b1/payments',
    'POST /api/bookings/b1/invoice', 'GET /api/invoices/i1']);
  assert.equal(f.calls[2].init.body, JSON.stringify({ amount: 100, mode: 'CASH', reference: null }));
});

test('dev sign-in posts the venue and role and returns the token', async () => {
  const f = fakeFetch([{ status: 200, body: { token: 'abc' } }]);
  const api = new VenueOps('', () => null, { fetch: f });
  assert.equal(await api.devToken('jrc', 'OWNER', 'Owner'), 'abc');
  assert.equal(f.calls[0].url, '/api/dev/token');
  assert.equal(f.calls[0].init.headers.Authorization, undefined);
});
