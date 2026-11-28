// VenueOps API client. Every call carries the session's bearer token; errors become ApiError with the
// server's stable code (ProblemDetail "code") and human message ("detail").

export class ApiError extends Error {
  constructor(status, code, message, body) {
    super(message);
    this.status = status;
    this.code = code;
    this.body = body;
  }
}

const q = v => encodeURIComponent(v);

export class VenueOps {
  /**
   * @param baseUrl  API origin ('' = same origin)
   * @param getToken () => JWT or null
   * @param opts     { fetch, onUnauthorized }
   */
  constructor(baseUrl, getToken, opts = {}) {
    this.baseUrl = String(baseUrl).replace(/\/$/, '');
    this.getToken = getToken;
    this.fetch = opts.fetch || ((...a) => fetch(...a));
    this.onUnauthorized = opts.onUnauthorized || (() => {});
  }

  async req(method, path, body) {
    const token = this.getToken ? this.getToken() : null;
    const headers = { 'Content-Type': 'application/json' };
    if (token) headers.Authorization = `Bearer ${token}`;
    const res = await this.fetch(this.baseUrl + path, {
      method, headers, body: body === undefined ? undefined : JSON.stringify(body),
    });
    if (res.status === 204) return null;
    const data = await res.json().catch(() => null);
    if (!res.ok) {
      if (res.status === 401) this.onUnauthorized();
      throw new ApiError(res.status, data?.code, data?.detail || res.statusText || `HTTP ${res.status}`, data);
    }
    return data;
  }
  get(p) { return this.req('GET', p); }
  post(p, b) { return this.req('POST', p, b); }
  put(p, b) { return this.req('PUT', p, b); }
  patch(p, b) { return this.req('PATCH', p, b); }
  del(p) { return this.req('DELETE', p); }

  // Sign-in (local profile only; production uses Identity Platform)
  async devToken(tenantSlug, role, name) {
    return (await this.post('/api/dev/token', { tenantSlug, role, name })).token;
  }

  // Today / reports
  today() { return this.get('/api/reports/today'); }
  monthly(months = 12) { return this.get(`/api/reports/monthly?months=${q(months)}`); }

  // Enquiries & follow-ups
  enquiries(stage) { return this.get('/api/enquiries' + (stage ? `?stage=${q(stage)}` : '')); }
  enquiry(id) { return this.get(`/api/enquiries/${q(id)}`); }
  history(id) { return this.get(`/api/enquiries/${q(id)}/history`); }
  createEnquiry(e) { return this.post('/api/enquiries', e); }
  advance(id) { return this.post(`/api/enquiries/${q(id)}/advance`); }
  logCall(id, note) { return this.post(`/api/enquiries/${q(id)}/calls`, { note }); }
  scheduleFollowUp(id, date) { return this.post(`/api/enquiries/${q(id)}/follow-up`, { date }); }
  markLost(id, reason) { return this.post(`/api/enquiries/${q(id)}/lost`, { reason }); }
  followUps() { return this.get('/api/enquiries/follow-ups'); }
  pipeline() { return this.get('/api/enquiries/pipeline'); }

  // Settings
  policy() { return this.get('/api/settings/policy'); }
  updatePolicy(p) { return this.put('/api/settings/policy', p); }

  // Halls & bookings (used by later screens)
  halls() { return this.get('/api/halls'); }
  availability(date) { return this.get(`/api/halls/availability?date=${q(date)}`); }
  bookingSheet(id) { return this.get(`/api/bookings/${q(id)}`); }
  estimate(b) { return this.post('/api/bookings/estimate', b); }

  // Payments & invoices (finance roles)
  outstanding() { return this.get('/api/payments/outstanding'); }
  payments(from, to) { return this.get(`/api/payments?from=${q(from)}&to=${q(to)}`); }
  recordPayment(bookingId, p) { return this.post(`/api/bookings/${q(bookingId)}/payments`, p); }
  issueInvoice(bookingId) { return this.post(`/api/bookings/${q(bookingId)}/invoice`); }
  invoice(id) { return this.get(`/api/invoices/${q(id)}`); }
  confirmBooking(b) { return this.post('/api/bookings', b); }
  upcoming() { return this.get('/api/bookings/upcoming'); }
}
