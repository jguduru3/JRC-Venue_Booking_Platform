// Enquiries (capture) and Lead follow-up (pipeline board). Pure: data in, HTML out. Data = EnquiryController.EnquiryView.
import { esc, shortDate } from '../format.js';
import { IGI } from '../../assets/brand.js';

export const SOURCES = [
  { value: 'WALK_IN', label: 'Walk-in' }, { value: 'PHONE', label: 'Phone' }, { value: 'AI_VOICE', label: 'AI voice' },
  { value: 'WHATSAPP', label: 'WhatsApp' }, { value: 'INSTAGRAM', label: 'Instagram' }, { value: 'WEBSITE', label: 'Website' },
  { value: 'REFERRAL', label: 'Referral' }, { value: 'CORPORATE', label: 'Corporate' },
];
const sourceLabel = v => SOURCES.find(s => s.value === v)?.label || v;

export const STAGES = [
  { value: 'NEW', label: 'New', chip: 'navy' }, { value: 'CONTACTED', label: 'Contacted', chip: '' },
  { value: 'FOLLOW_UP', label: 'Follow-up', chip: '' }, { value: 'INTERESTED', label: 'Interested', chip: '' },
  { value: 'WON', label: 'Won', chip: 'good' }, { value: 'LOST', label: 'Lost', chip: 'crit' },
];
const stage = v => STAGES.find(s => s.value === v) || { label: v, chip: '' };
const stageChip = v => `<span class="chip ${stage(v).chip}">${stage(v).label}</span>`;
const isOpen = e => e.stage !== 'WON' && e.stage !== 'LOST';

export const EVENT_TYPES = ['Wedding', 'Reception', 'Engagement', 'Half-saree', 'Birthday', 'Corporate', 'Conference',
  'Exhibition', 'Seminar', 'Product launch', 'AGM'];

/** Source filter and free-text search on name or phone; newest first. */
export function filterEnquiries(list, { source, q } = {}) {
  const needle = (q || '').trim().toLowerCase();
  return list
    .filter(e => !source || e.source === source)
    .filter(e => !needle || e.customerName.toLowerCase().includes(needle) || e.phone.includes(needle))
    .sort((a, b) => String(b.createdAt).localeCompare(String(a.createdAt)));
}

export function isOverdue(e, todayIso) {
  return isOpen(e) && !!e.followUpOn && e.followUpOn < todayIso;
}

export function renderEnquiryTable(list) {
  const rows = list.map(e => `<tr class="click" data-id="${esc(e.id)}">
    <td><b>${esc(e.customerName)}</b><br><span class="muted-sm">${esc(e.phone)}</span></td>
    <td>${esc(e.eventType)}</td><td>${shortDate(e.eventDate)}</td><td>${e.guests ?? '—'}</td>
    <td><span class="chip">${esc(sourceLabel(e.source))}</span></td><td>${stageChip(e.stage)}</td><td>${esc(e.owner || '—')}</td></tr>`).join('');
  return `<div class="tbl"><table><tr><th>Customer</th><th>Event</th><th>Event date</th><th>Guests</th><th>Source</th><th>Status</th><th>Owner</th></tr>
    ${rows || '<tr><td colspan="7" class="empty">No enquiries match.</td></tr>'}</table></div>`;
}

export function renderEnquiriesPage(list, filter = {}) {
  const shown = filterEnquiries(list, filter);
  const seg = [{ value: '', label: 'All' }, ...SOURCES].map(s =>
    `<button data-source="${s.value}" class="${(filter.source || '') === s.value ? 'on' : ''}">${s.label}</button>`).join('');
  return `<h1>Enquiries</h1><p class="sub">Every enquiry from every channel, in one place.</p>
    <div class="toolbar"><a class="btn" href="#enquiries/new">+ New enquiry</a></div>
    <div class="card"><div class="toolbar"><div class="seg">${seg}</div><span class="spacer"></span>
      <input type="search" id="enq-q" style="max-width:220px" placeholder="Search name or phone" value="${esc(filter.q || '')}" aria-label="Search enquiries"></div>
      ${renderEnquiryTable(shown)}</div>`;
}

/** Same rules as EnquiryController.CreateRequest, so most mistakes are caught before the round trip. */
export function validateEnquiry(f) {
  const err = {};
  if (!String(f.customerName || '').trim()) err.customerName = 'Name is required';
  if (!/^[0-9+ ]{10,15}$/.test(String(f.phone || '').trim())) err.phone = 'Enter a 10 to 15 digit phone number';
  if (!String(f.eventType || '').trim()) err.eventType = 'Event type is required';
  if (String(f.guests ?? '').trim() !== '' && !(Number.isInteger(+f.guests) && +f.guests > 0)) err.guests = 'Guests must be a positive number';
  if (!SOURCES.some(s => s.value === f.source)) err.source = 'Choose where the enquiry came from';
  return err;
}

const blank = v => (v === undefined || v === null || String(v).trim() === '' ? null : String(v).trim());

export function toCreateRequest(f) {
  return {
    customerName: String(f.customerName).trim(), phone: String(f.phone).trim(), eventType: String(f.eventType).trim(),
    eventDate: blank(f.eventDate), guests: blank(f.guests) === null ? null : +f.guests, source: f.source,
    owner: blank(f.owner), notes: blank(f.notes), corporate: false,
  };
}

export function renderNewEnquiryForm(values = {}, errors = {}) {
  const field = (name, label, input) => `<label class="f">${label}${input}${errors[name] ? `<span class="err" role="alert">${esc(errors[name])}</span>` : ''}</label>`;
  const v = n => esc(values[n] ?? '');
  return `<h1>New enquiry</h1><p class="sub">Captured details go straight into lead follow-up.</p>
    <form id="enq-form" class="card" novalidate>
      ${field('customerName', 'Customer name', `<input type="text" name="customerName" value="${v('customerName')}" required autocomplete="off">`)}
      ${field('phone', 'Phone', `<input type="tel" name="phone" value="${v('phone')}" required inputmode="tel">`)}
      <div class="grid g2" style="gap:10px">
        ${field('eventType', 'Event', `<select name="eventType">${EVENT_TYPES.map(t => `<option ${values.eventType === t ? 'selected' : ''}>${t}</option>`).join('')}</select>`)}
        ${field('eventDate', 'Event date', `<input type="date" name="eventDate" value="${v('eventDate')}">`)}
        ${field('guests', 'Guests', `<input type="number" name="guests" min="1" value="${v('guests')}">`)}
        ${field('source', 'Source', `<select name="source"><option value="">Choose…</option>${SOURCES.map(s => `<option value="${s.value}" ${values.source === s.value ? 'selected' : ''}>${s.label}</option>`).join('')}</select>`)}
        ${field('owner', 'Owner (optional, auto-assigned if blank)', `<input type="text" name="owner" value="${v('owner')}">`)}
      </div>
      ${field('notes', 'Notes', `<textarea name="notes" rows="3">${v('notes')}</textarea>`)}
      <div style="display:flex;gap:8px;margin-top:6px"><button class="btn" type="submit">Save enquiry</button><a class="btn ghost" href="#enquiries">Cancel</a></div>
    </form>`;
}

function leadCard(e, todayIso) {
  const overdue = isOverdue(e, todayIso);
  const due = isOpen(e) && e.followUpOn
    ? ` · ${overdue ? '<span class="od">Overdue</span>' : e.followUpOn === todayIso ? '<span class="dt">Today</span>' : shortDate(e.followUpOn)}` : '';
  const id = esc(e.id);
  const acts = !isOpen(e) ? '' : `<div class="acts">
      ${e.stage === 'INTERESTED'
        ? `<button class="btn sm" data-act="book" data-id="${id}">Confirm booking</button>`
        : `<button class="btn sm" data-act="advance" data-id="${id}">Next →</button>`}
      <button class="btn sm ghost" data-act="call" data-id="${id}" title="Log call" aria-label="Log call">${IGI.phone}</button>
      <button class="btn sm ghost" data-act="lost" data-id="${id}" title="Mark lost" aria-label="Mark lost">✕</button></div>`;
  return `<div class="lead${overdue ? ' overdue' : ''}" data-id="${id}"><b>${esc(e.customerName)}</b>
    <div class="meta">${esc(e.eventType)} · ${shortDate(e.eventDate)}${e.guests ? ` · ${e.guests} guests` : ''}</div>
    <div class="meta">${esc(e.owner || 'Unassigned')}${due}</div>${acts}</div>`;
}

export function renderBoard(list, todayIso) {
  return `<div class="kan">${STAGES.map(s => {
    const col = list.filter(e => e.stage === s.value);
    return `<div class="col"><h4>${s.label}<span class="count">${col.length}</span></h4>${col.map(e => leadCard(e, todayIso)).join('')}</div>`;
  }).join('')}</div>`;
}

export function renderLeadsPage(list, todayIso) {
  const overdue = list.filter(e => isOverdue(e, todayIso));
  const alert = overdue.length ? `<div class="card alert-crit"><b>Missed follow-ups · ${overdue.length}</b>
    <div>${overdue.map(e => `${esc(e.customerName)} (${esc(e.owner || 'Unassigned')}, due ${shortDate(e.followUpOn)})`).join(' · ')}</div></div>` : '';
  return `<h1>Lead follow-up</h1><p class="sub">Every enquiry is a trackable lead. Confirming a booking marks it won.</p>${alert}${renderBoard(list, todayIso)}`;
}
