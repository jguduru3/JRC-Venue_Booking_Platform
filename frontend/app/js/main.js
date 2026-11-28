// App controller: session, routing and DOM events. Views stay pure (see js/views); this file only wires them up.
import { VenueOps, ApiError } from './api.js';
import { Session } from './auth.js';
import { esc } from './format.js';
import { navFor, renderRail, renderTop, renderTabs, ROUTES } from './views/shell.js';
import { renderPaymentsPage, renderPaymentForm, renderInvoice, validatePayment, toPaymentRequest } from './views/payments.js';
import { renderLogin } from './views/login.js';
import { renderToday } from './views/today.js';
import { draftFromEnquiry, validateBooking, toBookingRequest, renderBookingForm, renderBookingSheet, canConfirm } from './views/booking.js';
import {
  renderEnquiriesPage, renderNewEnquiryForm, renderLeadsPage, validateEnquiry, toCreateRequest,
} from './views/enquiries.js';

const config = window.VENUEOPS_CONFIG || { apiBase: '', auth: 'dev' };
const session = new Session(window.sessionStorage);
const api = new VenueOps(config.apiBase, () => session.token(), {
  onUnauthorized: () => { session.end(); showLogin('Your session has ended. Please sign in again.'); },
});

const $ = s => document.querySelector(s);
const main = () => $('#main');
let state = { enquiries: [], filter: {}, today: null };

// ---------- feedback ----------
function toast(msg) {
  const el = $('#toast');
  el.textContent = msg;
  el.classList.add('on');
  clearTimeout(el._t);
  el._t = setTimeout(() => el.classList.remove('on'), 2800);
}
function modal(html) { $('#modalBody').innerHTML = html; $('#modal').classList.add('on'); $('#modalBody').querySelector('input,textarea,button')?.focus(); }
function closeModal() { $('#modal').classList.remove('on'); }
function failure(e) {
  if (e instanceof ApiError && e.status === 401) return;
  const msg = e instanceof ApiError ? e.message : 'Could not reach the server. Check your connection and try again.';
  toast(msg);
  return msg;
}
const loading = () => { main().innerHTML = '<p class="loading">Loading…</p>'; };
const errorPage = msg => { main().innerHTML = `<div class="card error-box"><b>Something went wrong</b><p>${esc(msg)}</p><button class="btn" id="retry">Try again</button></div>`; $('#retry').onclick = route; };

// ---------- sign-in ----------
function showLogin(error = '') {
  $('#chrome').hidden = true;
  const box = $('#login');
  box.hidden = false;
  box.innerHTML = renderLogin(config.auth, error);
  const form = $('#login-form');
  if (!form) return;
  form.onsubmit = async ev => {
    ev.preventDefault();
    const f = Object.fromEntries(new FormData(form));
    if (!f.tenantSlug.trim() || !f.name.trim()) return showLogin('Enter the venue code and your name.');
    try {
      session.start(await api.devToken(f.tenantSlug.trim(), f.role, f.name.trim()));
      startApp();
    } catch (e) {
      showLogin(e instanceof ApiError ? (e.status === 404 ? 'Unknown venue code.' : e.message) : (e.message || 'Sign-in failed.'));
    }
  };
}

// ---------- shell ----------
function signOut() { session.end(); location.hash = ''; showLogin(); }

function startApp() {
  $('#login').hidden = true;
  $('#chrome').hidden = false;
  const first = navFor(session.user().roles)[0];
  if (!location.hash) location.hash = first ? `#${first.route}` : '#none';
  route();
}

function renderChrome(current) {
  const user = session.user();
  const nav = navFor(user.roles);
  $('#igrail').innerHTML = renderRail(nav, current, user);
  $('#igtop').innerHTML = renderTop(current);
  $('#igtabs').innerHTML = renderTabs(nav, current);
  $('#signout').onclick = signOut;
  const m = $('#signout-m');
  if (m) m.onclick = signOut;
}

// ---------- routes ----------
async function route() {
  if (!session.isSignedIn()) return showLogin();
  const [name, arg, arg2] = location.hash.replace(/^#/, '').split('/');
  renderChrome(name);
  closeModal();
  if (ROUTES.some(r => r.route === name) && !navFor(session.user().roles).some(n => n.route === name)) { main().innerHTML = '<div class="card"><b>Not available for your role.</b></div>'; return; }
  try {
    if (name === 'today') return await showToday();
    if (name === 'enquiries' && arg === 'new') return showNewEnquiry();
    if (name === 'enquiries') return await showEnquiries();
    if (name === 'leads') return await showLeads();
    if (name === 'bookings' && arg === 'new' && arg2) return await showConfirmBooking(arg2);
    if (name === 'bookings' && arg) return await showBookingSheet(arg);
    if (name === 'payments') return await showPayments();
    if (name === 'invoices' && arg) return await showInvoice(arg);
    main().innerHTML = `<div class="card"><b>This screen is not connected yet.</b><p class="sub">It is next in the build order. <a href="#today">Back to Today</a></p></div>`;
  } catch (e) {
    errorPage(failure(e) || 'Please try again.');
  }
}

async function showToday() {
  loading();
  state.today = await api.today();
  main().innerHTML = renderToday(state.today, session.user(), new Date());
}

async function showEnquiries() {
  loading();
  state.enquiries = await api.enquiries();
  drawEnquiries();
}
function drawEnquiries() {
  main().innerHTML = renderEnquiriesPage(state.enquiries, state.filter);
  main().querySelectorAll('[data-source]').forEach(b => { b.onclick = () => { state.filter.source = b.dataset.source || undefined; drawEnquiries(); }; });
  const q = $('#enq-q');
  q.oninput = () => { state.filter.q = q.value; const pos = q.selectionStart; drawEnquiries(); const n = $('#enq-q'); n.focus(); n.setSelectionRange(pos, pos); };
  main().querySelectorAll('tr[data-id]').forEach(tr => { tr.onclick = () => showEnquiryDetail(tr.dataset.id); });
}

async function showEnquiryDetail(id) {
  try {
    const [e, log] = await Promise.all([api.enquiry(id), api.history(id)]);
    modal(`<div class="eyebrow">${esc(e.source)} · ${esc(e.stage)}</div><h1 style="font-size:22px">${esc(e.customerName)}</h1>
      <p class="sub">${esc(e.phone)}${e.email ? ' · ' + esc(e.email) : ''}</p>
      <table>${[['Event', e.eventType], ['Event date', e.eventDate || '—'], ['Guests', e.guests ?? '—'], ['Owner', e.owner || '—'],
        ['Next follow-up', e.followUpOn || '—'], ['Notes', e.notes || '—']].map(([k, v]) =>
        `<tr><td class="muted-sm" style="width:40%">${k}</td><td><b>${esc(v)}</b></td></tr>`).join('')}</table>
      <h2 style="margin-top:16px">History</h2>${log.slice().reverse().map(l =>
        `<div class="muted-sm" style="padding:4px 0">${esc(new Date(l.at).toLocaleString('en-IN'))} · ${esc(l.by)} · ${esc(l.note)}</div>`).join('') || '<p class="muted-sm">No history yet.</p>'}
      <div style="margin-top:14px;display:flex;gap:8px"><a class="btn ghost" href="#leads">Lead follow-up →</a><button class="btn ghost" id="m-close">Close</button></div>`);
    $('#m-close').onclick = closeModal;
  } catch (err) { failure(err); }
}

function showNewEnquiry(values = { eventType: 'Wedding' }, errors = {}) {
  main().innerHTML = renderNewEnquiryForm(values, errors);
  const form = $('#enq-form');
  form.onsubmit = async ev => {
    ev.preventDefault();
    const f = Object.fromEntries(new FormData(form));
    const errs = validateEnquiry(f);
    if (Object.keys(errs).length) return showNewEnquiry(f, errs);
    const btn = form.querySelector('button[type=submit]');
    btn.disabled = true;
    try {
      const created = await api.createEnquiry(toCreateRequest(f));
      toast(`Enquiry saved and assigned to ${created.owner || 'the team'}`);
      location.hash = '#enquiries';
    } catch (e) {
      btn.disabled = false;
      failure(e);
    }
  };
}

async function showLeads() {
  loading();
  const list = await api.enquiries();
  state.today = state.today || await api.today(); // the server's date decides what is overdue
  const today = state.today.date;
  main().innerHTML = renderLeadsPage(list, today);
  main().querySelectorAll('[data-act]').forEach(b => { b.onclick = () => leadAction(b.dataset.act, b.dataset.id); });
}

function leadAction(act, id) {
  if (act === 'advance') return run(api.advance(id), 'Moved to the next stage');
  if (act === 'book') { location.hash = `#bookings/new/${id}`; return; }
  const isCall = act === 'call';
  modal(`<h1 style="font-size:20px">${isCall ? 'Log call' : 'Mark as lost'}</h1>
    <form id="m-form"><label class="f">${isCall ? 'What was discussed' : 'Reason (required)'}<textarea name="text" rows="3" ${isCall ? '' : 'required'}></textarea></label>
    <div style="display:flex;gap:8px"><button class="btn" type="submit">${isCall ? 'Save call' : 'Mark lost'}</button><button class="btn ghost" type="button" id="m-cancel">Cancel</button></div></form>`);
  $('#m-cancel').onclick = closeModal;
  $('#m-form').onsubmit = ev => {
    ev.preventDefault();
    const text = new FormData(ev.target).get('text').trim();
    if (!isCall && !text) return toast('Give a reason so the team can learn from lost leads.');
    closeModal();
    run(isCall ? api.logCall(id, text) : api.markLost(id, text), isCall ? 'Call logged · next follow-up in 2 days' : 'Marked as lost');
  };
}

async function run(promise, okMsg) {
  try { await promise; toast(okMsg); await showLeads(); } catch (e) { failure(e); }
}

// ---------- bookings ----------
async function showBookingSheet(id) {
  loading();
  const [sheet, halls] = await Promise.all([api.bookingSheet(id), api.halls()]);
  main().innerHTML = renderBookingSheet(sheet, halls, { finance: isFinance() });
  const due = { bookingId: sheet.booking.id, customerName: sheet.booking.customerName, reference: sheet.booking.reference,
    balance: sheet.dues.balance, nextDue: sheet.dues.nextDue };
  wireFinanceActions(() => due);
}

async function showConfirmBooking(enquiryId) {
  loading();
  const [enquiry, halls, today] = await Promise.all([api.enquiry(enquiryId), api.halls(), state.today || api.today()]);
  state.today = today;
  if (enquiry.stage === 'WON' && enquiry.bookingId) { location.hash = `#bookings/${enquiry.bookingId}`; return; }
  const bk = { enquiry, halls, draft: draftFromEnquiry(enquiry, halls), estimate: null, seq: 0 };
  drawBooking(bk);
  refreshEstimate(bk);
}

function drawBooking(bk, focusKey) {
  const errors = validateBooking(bk.draft, state.today.date);
  main().innerHTML = renderBookingForm(bk.enquiry, bk.halls, bk.draft, bk.estimate, errors);
  const form = $('#bk-form');
  const changed = () => { drawBooking(bk); refreshEstimate(bk); };
  form.querySelectorAll('[name]').forEach(el => {
    el.onchange = () => {
      bk.draft[el.name] = el.value;
      if (el.name === 'hallId') bk.draft.sectionCode = '';
      changed();
    };
  });
  form.querySelectorAll('[data-line]').forEach(el => {
    el.onchange = () => { bk.draft.lineItems[+el.dataset.line][el.dataset.field] = el.value; changed(); };
  });
  form.querySelectorAll('[data-remove-line]').forEach(b => { b.onclick = () => { bk.draft.lineItems.splice(+b.dataset.removeLine, 1); changed(); }; });
  $('#bk-add-line').onclick = () => { bk.draft.lineItems.push({ code: 'OTHER', description: '', quantity: 1, unitPrice: '' }); drawBooking(bk); };
  form.querySelectorAll('[data-slot]').forEach(b => { b.onclick = () => { bk.draft.slot = b.dataset.slot; changed(); }; });
  form.querySelectorAll('[data-section]').forEach(b => { b.onclick = () => { bk.draft.sectionCode = b.dataset.section; changed(); }; });
  form.querySelectorAll('[data-package]').forEach(b => { b.onclick = () => { bk.draft.packageType = b.dataset.package; changed(); }; });
  form.onsubmit = ev => { ev.preventDefault(); confirmBooking(bk); };
}

/** Ask the server for price, schedule and clashes. Only the latest answer is used. */
async function refreshEstimate(bk) {
  const seq = ++bk.seq;
  if (Object.keys(validateBooking(bk.draft, state.today.date)).length) { bk.estimate = null; return; }
  try {
    const est = await api.estimate(toBookingRequest(bk.draft, bk.enquiry));
    if (seq !== bk.seq) return;
    bk.estimate = est;
  } catch (e) {
    if (seq !== bk.seq) return;
    bk.estimate = null;
    failure(e);
  }
  drawBooking(bk);
}

async function confirmBooking(bk) {
  if (!canConfirm(bk.draft, bk.estimate)) return;
  const btn = $('#bk-confirm');
  btn.disabled = true;
  try {
    const b = await api.confirmBooking(toBookingRequest(bk.draft, bk.enquiry));
    state.today = null; // dashboard numbers changed
    toast(`Booking ${b.reference} confirmed`);
    location.hash = `#bookings/${b.id}`;
  } catch (e) {
    failure(e);
    refreshEstimate(bk); // e.g. someone else just took the date: show the clash
  }
}

// ---------- payments & invoices ----------
const isFinance = () => session.hasAnyRole('OWNER', 'MANAGER', 'ACCOUNTS');

async function showPayments() {
  loading();
  state.today = state.today || await api.today();
  const today = state.today.date;
  const [out, month] = await Promise.all([api.outstanding(), api.payments(today.slice(0, 8) + '01', today)]);
  main().innerHTML = renderPaymentsPage(out, month);
  wireFinanceActions(id => out.rows.find(r => r.bookingId === id));
}

/** Buttons with data-pay / data-invoice on the current page. `dueFor(bookingId)` returns the row to pay against. */
function wireFinanceActions(dueFor) {
  main().querySelectorAll('[data-pay]').forEach(b => { b.onclick = () => openPayment(dueFor(b.dataset.pay)); });
  main().querySelectorAll('[data-invoice]').forEach(b => { b.onclick = () => openInvoice(b.dataset.invoice); });
}

function openPayment(due, values = {}, errors = {}) {
  modal(renderPaymentForm(due, values, errors));
  $('#pay-cancel').onclick = closeModal;
  $('#pay-form').onsubmit = async ev => {
    ev.preventDefault();
    const f = Object.fromEntries(new FormData(ev.target));
    const errs = validatePayment(f, due.balance);
    if (Object.keys(errs).length) return openPayment(due, f, errs);
    ev.target.querySelector('button[type=submit]').disabled = true;
    try {
      const p = await api.recordPayment(due.bookingId, toPaymentRequest(f));
      closeModal();
      state.today = null;
      toast(`Payment saved · receipt ${p.receiptNo}`);
      route();
    } catch (e) {
      openPayment(due, f, { amount: e instanceof ApiError ? e.message : 'Could not save. Try again.' });
    }
  };
}

/** Opens the booking's tax invoice; issuing a new one (a permanent GST number) needs an explicit confirmation. */
async function openInvoice(bookingId) {
  try {
    const existing = (await api.get('/api/invoices')).find(i => i.bookingId === bookingId);
    if (existing) { location.hash = `#invoices/${existing.id}`; return; }
    modal(`<h1 style="font-size:20px">Issue tax invoice?</h1>
      <p class="sub">This assigns the next GST invoice number for this financial year. Invoice numbers cannot be reused or deleted.</p>
      <div style="display:flex;gap:8px"><button class="btn" id="inv-issue">Issue invoice</button><button class="btn ghost" id="inv-cancel">Cancel</button></div>`);
    $('#inv-cancel').onclick = closeModal;
    $('#inv-issue').onclick = async () => {
      $('#inv-issue').disabled = true;
      try {
        const inv = await api.issueInvoice(bookingId);
        closeModal();
        toast(`Invoice ${inv.number} issued`);
        location.hash = `#invoices/${inv.id}`;
      } catch (e) { closeModal(); failure(e); }
    };
  } catch (e) { failure(e); }
}

async function showInvoice(id) {
  loading();
  main().innerHTML = renderInvoice(await api.invoice(id));
  $('#inv-print').onclick = () => window.print();
}

// ---------- boot ----------
$('#modal').addEventListener('click', e => { if (e.target.id === 'modal') closeModal(); });
document.addEventListener('keydown', e => { if (e.key === 'Escape') closeModal(); });
window.addEventListener('hashchange', route);
if (session.isSignedIn()) startApp(); else showLogin();
