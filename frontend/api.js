// VenueOps API client for the web/mobile front end.
// Usage:
//   import { VenueOps } from './api.js';
//   const api = new VenueOps('https://api.example.com', () => firebaseUser.getIdToken());
//   const today = await api.today();
export class VenueOps {
  constructor(baseUrl, getToken) {
    this.baseUrl = baseUrl.replace(/\/$/, '');
    this.getToken = getToken; // async () => JWT (Identity Platform ID token; dev: POST /api/dev/token)
  }

  async req(method, path, body, headers = {}) {
    const token = this.getToken ? await this.getToken() : null;
    const res = await fetch(this.baseUrl + path, {
      method,
      headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}), ...headers },
      body: body === undefined ? undefined : JSON.stringify(body),
    });
    if (res.status === 204) return null;
    const data = await res.json().catch(() => null);
    if (!res.ok) {
      const err = new Error(data?.detail || res.statusText);
      err.status = res.status; err.code = data?.code; err.body = data;
      throw err;
    }
    return data;
  }
  get(p) { return this.req('GET', p); }
  post(p, b) { return this.req('POST', p, b); }
  patch(p, b) { return this.req('PATCH', p, b); }
  put(p, b) { return this.req('PUT', p, b); }

  // Today / reports
  today() { return this.get('/api/reports/today'); }
  monthly(months = 12) { return this.get(`/api/reports/monthly?months=${months}`); }
  // Halls & calendar
  halls() { return this.get('/api/halls'); }
  availability(date) { return this.get(`/api/halls/availability?date=${date}`); }
  blockDate(hallId, date, slot, reason) { return this.post(`/api/halls/${hallId}/blocks`, { date, slot, reason }); }
  // Enquiries & follow-ups
  enquiries(stage) { return this.get('/api/enquiries' + (stage ? `?stage=${stage}` : '')); }
  createEnquiry(e) { return this.post('/api/enquiries', e); }
  logCall(id, note) { return this.post(`/api/enquiries/${id}/calls`, { note }); }
  advance(id) { return this.post(`/api/enquiries/${id}/advance`); }
  followUps() { return this.get('/api/enquiries/follow-ups'); }
  pipeline() { return this.get('/api/enquiries/pipeline'); }
  // Bookings & payments
  confirmBooking(b) { return this.post('/api/bookings', b); }
  bookingSheet(id) { return this.get(`/api/bookings/${id}`); }
  upcoming() { return this.get('/api/bookings/upcoming'); }
  recordPayment(bookingId, amount, mode, reference) { return this.post(`/api/bookings/${bookingId}/payments`, { amount, mode, reference }); }
  outstanding() { return this.get('/api/payments/outstanding'); }
  invoice(bookingId) { return this.post(`/api/bookings/${bookingId}/invoice`); }
  paymentLink(bookingId) { return this.post(`/api/bookings/${bookingId}/payment-link`); }
  // Operations
  vendorTasks(bookingId) { return this.get(`/api/vendors/tasks?bookingId=${bookingId}`); }
  issues(openOnly = true) { return this.get(`/api/issues?openOnly=${openOnly}`); }
  reportIssue(i) { return this.post('/api/issues', i); }
  valetBoard() { return this.get('/api/valet/board'); }
  // Convention modules
  expos() { return this.get('/api/expos'); }
  stalls(expoId) { return this.get(`/api/expos/${expoId}/stalls`); }
  delegateStats(bookingId) { return this.get(`/api/delegates/stats?bookingId=${bookingId}`); }
  checkIn(passCode) { return this.post(`/api/delegates/check-in/${passCode}`); }
  kitchenSheet(menuId) { return this.get(`/api/catering/menus/${menuId}/kitchen-sheet`); }
}

// Local development helper: get a token without Identity Platform (local profile only).
export async function devToken(baseUrl, tenantSlug, role, extra = {}) {
  const res = await fetch(`${baseUrl}/api/dev/token`, {
    method: 'POST', headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ tenantSlug, role, ...extra }),
  });
  return (await res.json()).token;
}
