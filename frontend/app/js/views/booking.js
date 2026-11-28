// Confirm a booking from a lead, and the booking sheet. Pure: data in, HTML out.
// Prices, schedule and clashes always come from the server (POST /api/bookings/estimate); nothing is priced here.
import { inr, esc, shortDate } from '../format.js';

export const SLOTS = [
  { value: 'FULL_DAY', label: 'Full day' }, { value: 'MORNING', label: 'Morning' }, { value: 'EVENING', label: 'Evening' },
];
const slotLabel = v => SLOTS.find(s => s.value === v)?.label || v;
const STATUS = { CONFIRMED: 'Confirmed', CANCELLED: 'Cancelled', COMPLETED: 'Completed' };
const DUE_STATE = { PAID: ['Paid', 'good'], DUE: ['Due', 'navy'], OVERDUE: ['Overdue', 'crit'] };
const plural = (n, word) => `${n} ${word}${n === 1 ? '' : 's'}`;

/** Smallest hall that seats everyone (the customer's own choice wins). */
function pickHall(halls, guests, preferred) {
  if (preferred && halls.some(h => h.id === preferred)) return preferred;
  const bySize = [...halls].sort((a, b) => a.capacity - b.capacity);
  return (bySize.find(h => h.capacity >= (guests || 0)) || bySize[bySize.length - 1])?.id || '';
}

export function draftFromEnquiry(e, halls) {
  const guests = e.guests ?? '';
  return {
    hallId: pickHall(halls, e.guests, e.hallId), sectionCode: '', slot: 'FULL_DAY', startDate: e.eventDate || '',
    days: 1, setupDays: 0, teardownDays: 0, guests, packageType: 'IN_HOUSE',
    lineItems: [{ code: 'CATERING', description: 'Catering (per plate)', quantity: guests, unitPrice: '' }],
  };
}

const isNum = v => String(v ?? '').trim() !== '' && Number.isFinite(+v);
const inRange = (v, lo, hi) => Number.isInteger(+v) && +v >= lo && +v <= hi && String(v).trim() !== '';

export function validateBooking(d, todayIso) {
  const err = {};
  if (!d.hallId) err.hallId = 'Choose a hall';
  if (!d.startDate) err.startDate = 'Choose the event date';
  else if (d.startDate < todayIso) err.startDate = 'The event date is in the past';
  if (!inRange(d.days, 1, 30)) err.days = 'Days must be 1 to 30';
  if (!(Number.isInteger(+d.guests) && +d.guests >= 1)) err.guests = 'Guests must be at least 1';
  if (!inRange(d.setupDays, 0, 5)) err.setupDays = 'Setup days must be 0 to 5';
  if (!inRange(d.teardownDays, 0, 5)) err.teardownDays = 'Teardown days must be 0 to 5';
  const badLine = l => !String(l.description || '').trim() || !(isNum(l.quantity) && +l.quantity > 0) || !(isNum(l.unitPrice) && +l.unitPrice >= 0);
  if ((d.lineItems || []).some(badLine)) err.lineItems = 'Each service needs a description, a quantity and a price';
  return err;
}

export function toBookingRequest(d, e) {
  return {
    enquiryId: e.id, customerName: e.customerName, customerPhone: e.phone, customerEmail: e.email ?? null,
    eventType: e.eventType, hallId: d.hallId, sectionCode: d.sectionCode || null, slot: d.slot, startDate: d.startDate,
    days: +d.days, setupDays: +d.setupDays, teardownDays: +d.teardownDays, guests: +d.guests, packageType: d.packageType,
    lineItems: (d.lineItems || []).map(l => ({ code: l.code, description: String(l.description).trim(), quantity: +l.quantity, unitPrice: +l.unitPrice })),
    corporate: !!e.corporate, companyName: e.companyName ?? null, gstin: e.gstin ?? null,
  };
}

/** Only a current, clash-free estimate that seats everyone can be confirmed. */
export function canConfirm(d, est) {
  return !!est && est.clashes.length === 0 && +d.guests <= est.capacity;
}

const err = (errors, k) => (errors[k] ? `<span class="err" role="alert">${esc(errors[k])}</span>` : '');

function summary(d, est) {
  if (!est) return '<p class="muted-sm">Fill in the details to see the price.</p>';
  const p = est.pricing;
  const row = (l, v, strong) => `<tr><td>${l}</td><td style="text-align:right">${strong ? `<b>${v}</b>` : v}</td></tr>`;
  const warn = [];
  if (est.clashes.length) {
    warn.push(`<div class="card alert-crit"><b>Not available</b><div>${est.clashes.map(c =>
      `${esc(c.label)} (${shortDate(c.from)}${c.to !== c.from ? `–${shortDate(c.to)}` : ''})`).join(' · ')}</div></div>`);
  }
  if (+d.guests > est.capacity) {
    warn.push(`<div class="card alert-crit"><b>${+d.guests} guests is more than this space holds (${est.capacity})</b></div>`);
  }
  return `${warn.join('')}<table class="mini">
      ${row('Hall rent', inr(p.hallRent))}${row('Services', inr(p.services))}
      ${+p.discount ? row('In-house package discount', `−${inr(p.discount)}`) : ''}
      ${row('Taxable', inr(p.taxable))}${row('GST 18%', inr(p.gst))}${row('Total', inr(p.total), true)}</table>
    <h3 style="margin-top:14px">Payment schedule</h3><table class="mini">${est.schedule.map(s =>
      `<tr><td>${esc(s.label)}</td><td>${shortDate(s.dueDate)}</td><td style="text-align:right">${inr(s.amount)}</td></tr>`).join('')}</table>`;
}

function seg(items, current, attr) {
  return `<div class="seg" style="display:flex;flex-wrap:wrap;margin-bottom:10px">${items.map(i =>
    `<button type="button" style="flex:1" data-${attr}="${esc(i.value)}" class="${current === i.value ? 'on' : ''}">${esc(i.label)}</button>`).join('')}</div>`;
}

export function renderBookingForm(e, halls, d, est, errors = {}) {
  const hall = halls.find(h => h.id === d.hallId);
  const sections = hall?.sections?.length
    ? `<div class="f">Hall section</div>${seg([{ value: '', label: 'Whole hall' }, ...hall.sections.map(s => ({ value: s, label: `Section ${s}` }))], d.sectionCode || '', 'section')}`
    : '';
  const num = (name, label, v, min, max) =>
    `<label class="f">${label}<input type="number" name="${name}" min="${min}" max="${max}" value="${esc(v)}">${err(errors, name)}</label>`;
  const lines = (d.lineItems || []).map((l, i) => `<tr>
      <td><input type="text" data-line="${i}" data-field="description" value="${esc(l.description)}" aria-label="Service"></td>
      <td><input type="number" min="0" data-line="${i}" data-field="quantity" value="${esc(l.quantity)}" aria-label="Quantity"></td>
      <td><input type="number" min="0" data-line="${i}" data-field="unitPrice" value="${esc(l.unitPrice)}" aria-label="Unit price (₹)"></td>
      <td><button type="button" class="btn sm ghost" data-remove-line="${i}" aria-label="Remove service">✕</button></td></tr>`).join('');
  const ok = canConfirm(d, est) && Object.keys(errors).length === 0;
  return `<div class="eyebrow">Confirm booking</div><h1>${esc(e.customerName)}</h1>
    <p class="sub">${esc(e.eventType)} · ${esc(e.phone)}</p>
    <form id="bk-form" novalidate><div class="grid g2" style="gap:16px;align-items:start">
    <div class="card"><h2>Schedule &amp; space</h2>
      <div class="grid g2" style="gap:10px">
        <label class="f">Hall<select name="hallId">${halls.map(h =>
          `<option value="${esc(h.id)}" ${h.id === d.hallId ? 'selected' : ''}>${esc(h.name)} · ${h.capacity}</option>`).join('')}</select>${err(errors, 'hallId')}</label>
        <label class="f">Start date<input type="date" name="startDate" value="${esc(d.startDate)}">${err(errors, 'startDate')}</label>
        ${num('days', 'Event days', d.days, 1, 30)}${num('guests', 'Guests', d.guests, 1, 100000)}
      </div>
      <div class="f">Time slot (each event day)</div>${seg(SLOTS, d.slot, 'slot')}
      ${sections}
      <div class="grid g2" style="gap:10px">${num('setupDays', 'Setup days before', d.setupDays, 0, 5)}${num('teardownDays', 'Teardown days after', d.teardownDays, 0, 5)}</div>
      <h2 style="margin-top:12px">Services</h2>
      <div class="f">Package</div>${seg([{ value: 'IN_HOUSE', label: 'All in-house' }, { value: 'CUSTOM', label: 'Custom vendors' }], d.packageType, 'package')}
      <div class="tbl"><table><tr><th>Service</th><th>Qty</th><th>Price (₹)</th><th></th></tr>${lines}</table></div>
      ${err(errors, 'lineItems')}<button type="button" class="btn sm ghost" id="bk-add-line">+ Add service</button>
    </div>
    <div class="card"><h2>Cost summary</h2>${summary(d, est)}
      <div style="display:flex;gap:8px;margin-top:14px"><button class="btn" type="submit" id="bk-confirm" ${ok ? '' : 'disabled'}>Confirm booking</button>
      <a class="btn ghost" href="#leads">Cancel</a></div></div>
    </div></form>`;
}

export function renderBookingSheet(sheet, halls, { finance = false } = {}) {
  const b = sheet.booking;
  const hallName = halls.find(h => h.id === b.hallId)?.name || 'Hall';
  const space = `${esc(hallName)}${b.sectionCode ? ` · Section ${esc(b.sectionCode)}` : ''}`;
  const extra = [b.setupDays ? plural(b.setupDays, 'setup day') : '', b.teardownDays ? plural(b.teardownDays, 'teardown day') : ''].filter(Boolean).join(' · ');
  const row = (l, v) => `<tr><td class="muted-sm" style="width:40%">${l}</td><td><b>${v}</b></td></tr>`;
  const statusChip = `<span class="chip ${b.status === 'CANCELLED' ? 'crit' : b.status === 'COMPLETED' ? '' : 'good'}">${STATUS[b.status] || esc(b.status)}</span>`;
  const actions = finance && b.status !== 'CANCELLED'
    ? `<div class="toolbar">${+sheet.dues.balance > 0 ? `<button class="btn" data-pay="${esc(b.id)}">Record payment</button>` : ''}
        <button class="btn ghost" data-invoice="${esc(b.id)}">Tax invoice</button></div>` : '';
  return `<div class="eyebrow">Booking sheet · ${esc(b.reference)}</div><h1>${esc(b.customerName)}</h1>
    <p class="sub">${esc(b.eventType)} · ${esc(b.customerPhone)} · ${statusChip}</p>${actions}
    <div class="grid g2" style="gap:16px;align-items:start">
      <div class="card"><h2>Schedule &amp; space</h2><table>
        ${row('Space', space)}${row('Dates', `${shortDate(b.startDate)}${b.endDate !== b.startDate ? ` – ${shortDate(b.endDate)}` : ''} · ${plural(b.days, 'day')}`)}
        ${row('Slot', slotLabel(b.slot))}${extra ? row('Setup', extra) : ''}${row('Guests', b.guests)}
        ${row('Package', b.packageType === 'IN_HOUSE' ? 'All in-house' : 'Custom vendors')}</table>
        <h2 style="margin-top:12px">Services</h2><table class="mini">${(b.lineItems || []).map(l =>
          `<tr><td>${esc(l.description)}</td><td>${l.quantity} × ${inr(l.unitPrice)}</td><td style="text-align:right">${inr(l.quantity * l.unitPrice)}</td></tr>`).join('') || '<tr><td>None</td></tr>'}</table></div>
      <div class="card"><h2>Money</h2><table class="mini">
        <tr><td>Hall rent</td><td style="text-align:right">${inr(b.hallRent)}</td></tr>
        <tr><td>Services</td><td style="text-align:right">${inr(b.servicesAmount)}</td></tr>
        ${+b.discount ? `<tr><td>In-house package discount</td><td style="text-align:right">−${inr(b.discount)}</td></tr>` : ''}
        <tr><td>GST 18%</td><td style="text-align:right">${inr(b.gstAmount)}</td></tr>
        <tr><td><b>Total</b></td><td style="text-align:right"><b>${inr(b.total)}</b></td></tr>
        <tr><td>Paid</td><td style="text-align:right">${inr(sheet.dues.paid)}</td></tr>
        <tr><td>Balance</td><td style="text-align:right">${inr(sheet.dues.balance)}</td></tr></table>
        <h3 style="margin-top:14px">Instalments</h3><table class="mini">${sheet.dues.lines.map(l => {
          const [label, chip] = DUE_STATE[l.state] || [l.state, ''];
          return `<tr><td>${esc(l.label)}</td><td>${shortDate(l.dueDate)}</td><td style="text-align:right">${inr(l.amount)}</td><td><span class="chip ${chip}">${label}</span></td></tr>`;
        }).join('')}</table></div>
    </div>`;
}
