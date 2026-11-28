// Payments & invoices: outstanding dues, collections, record a payment, GST tax invoice. Pure: data in, HTML out.
import { inr, esc, shortDate } from '../format.js';

/** Modes staff record by hand. GATEWAY payments are recorded by the payment-gateway webhook. */
export const MODES = [
  { value: 'UPI', label: 'UPI' }, { value: 'BANK_TRANSFER', label: 'Bank transfer' }, { value: 'CASH', label: 'Cash' },
  { value: 'CARD', label: 'Card' }, { value: 'CHEQUE', label: 'Cheque' },
];
const modeLabel = v => (v === 'GATEWAY' ? 'Online (gateway)' : MODES.find(m => m.value === v)?.label || v);
const DUE_STATE = { PAID: ['Paid', 'good'], DUE: ['Due', 'navy'], OVERDUE: ['Overdue', 'crit'] };

/** Same rules as PaymentService: amount above zero and within the balance; a reference for anything but cash. */
export function validatePayment(f, balance) {
  const err = {};
  const amt = Number(f.amount);
  if (!(Number.isFinite(amt) && amt > 0)) err.amount = 'Enter an amount above zero';
  else if (amt > Number(balance) + 1e-9) err.amount = `More than the balance of ${inr(balance)}`;
  if (f.mode !== 'CASH' && !String(f.reference || '').trim()) err.reference = 'Enter the UTR, cheque or transaction number';
  return err;
}

export function toPaymentRequest(f) {
  const ref = String(f.reference || '').trim();
  return { amount: Number(f.amount), mode: f.mode, reference: ref || null };
}

export function collectionsByMode(payments) {
  const m = new Map();
  for (const p of payments) {
    const cur = m.get(p.mode) || { mode: p.mode, label: modeLabel(p.mode), total: 0, count: 0 };
    cur.total += Number(p.amount);
    cur.count += 1;
    m.set(p.mode, cur);
  }
  return [...m.values()].sort((a, b) => b.total - a.total);
}

const chip = state => { const [l, c] = DUE_STATE[state] || [state, '']; return `<span class="chip ${c}">${l}</span>`; };

export function renderPaymentsPage(out, monthPayments) {
  const collected = monthPayments.reduce((a, p) => a + Number(p.amount), 0);
  const rows = [...out.rows].sort((a, b) => Number(b.overdue) - Number(a.overdue) || String(a.eventDate).localeCompare(String(b.eventDate)));
  const kpi = (l, v, s, cls = '') => `<div class="card kpi td-kpi"><span class="lbl">${l}</span><span class="num">${v}</span><span class="dl ${cls}">${s}</span></div>`;
  const table = rows.length ? `<div class="tbl"><table><tr><th>Customer</th><th>Event</th><th>Total</th><th>Paid</th><th>Balance</th><th>Next due</th><th></th></tr>
    ${rows.map(r => `<tr>
      <td><a href="#bookings/${esc(r.bookingId)}"><b>${esc(r.customerName)}</b></a><br><span class="muted-sm">${esc(r.reference)}</span></td>
      <td>${shortDate(r.eventDate)}</td><td>${inr(r.total)}</td><td>${inr(r.paid)}</td><td><b>${inr(r.balance)}</b></td>
      <td>${r.nextDue ? `${esc(r.nextDue.label)}<br><span class="muted-sm">${inr(r.nextDue.outstanding)} · ${shortDate(r.nextDue.dueDate)}</span> ${chip(r.nextDue.state)}` : '—'}</td>
      <td style="white-space:nowrap"><button class="btn sm" data-pay="${esc(r.bookingId)}">Record payment</button>
        <button class="btn sm ghost" data-invoice="${esc(r.bookingId)}">Invoice</button></td></tr>`).join('')}</table></div>`
    : '<p class="td-empty">Nothing outstanding. Every confirmed booking is fully paid.</p>';
  const modes = collectionsByMode(monthPayments);
  return `<h1>Payments &amp; invoices</h1><p class="sub">Dues by booking, receipts and GST invoices.</p>
    <div class="td-kpis" style="margin-bottom:16px">
      ${kpi('Outstanding', inr(out.totalOutstanding), out.overdueCount ? `${out.overdueCount} overdue` : 'None overdue', out.overdueCount ? 'bad' : '')}
      ${kpi('Collected this month', inr(collected), `${monthPayments.length} payments`)}
    </div>
    <div class="card"><h2>Bookings &amp; dues</h2>${table}</div>
    <div class="card" style="margin-top:16px"><h2>Collected this month by mode</h2>${modes.length ? `<table class="mini">${modes.map(m =>
      `<tr><td>${esc(m.label)}</td><td>${m.count} ${m.count === 1 ? 'payment' : 'payments'}</td><td style="text-align:right">${inr(m.total)}</td></tr>`).join('')}</table>` : '<p class="muted-sm">No payments yet this month.</p>'}</div>`;
}

/** @param due a row with customerName, reference, balance and nextDue (outstanding row or booking sheet summary). */
export function renderPaymentForm(due, values = {}, errors = {}) {
  const amount = values.amount ?? (due.nextDue ? Number(due.nextDue.outstanding) : Number(due.balance));
  const e = k => (errors[k] ? `<span class="err" role="alert">${esc(errors[k])}</span>` : '');
  return `<div class="eyebrow">Record payment · ${esc(due.reference)}</div><h1 style="font-size:22px">${esc(due.customerName)}</h1>
    <p class="sub">${due.nextDue ? `${esc(due.nextDue.label)} · due ${shortDate(due.nextDue.dueDate)} · ` : ''}Balance ${inr(due.balance)}</p>
    <form id="pay-form" novalidate><div class="grid g2" style="gap:10px">
      <label class="f">Amount (₹)<input type="number" name="amount" min="1" step="0.01" value="${esc(amount)}" required>${e('amount')}</label>
      <label class="f">Mode<select name="mode">${MODES.map(m => `<option value="${m.value}" ${(values.mode || 'UPI') === m.value ? 'selected' : ''}>${m.label}</option>`).join('')}</select></label></div>
      <label class="f">Reference (UTR / cheque / transaction no.)<input type="text" name="reference" value="${esc(values.reference || '')}" autocomplete="off">${e('reference')}</label>
      <div style="display:flex;gap:8px"><button class="btn" type="submit">Save payment</button><button type="button" class="btn ghost" id="pay-cancel">Cancel</button></div></form>`;
}

export function renderInvoice(inv) {
  const s = inv.seller || {};
  const interstate = Number(inv.igst) > 0;
  const money = v => (Number(v) < 0 ? `−${inr(-Number(v))}` : inr(v));
  const row = (l, v, b) => `<tr><td>${l}</td><td style="text-align:right">${b ? `<b>${v}</b>` : v}</td></tr>`;
  return `<div class="invoice card" id="invoice">
    <div style="display:flex;justify-content:space-between;gap:16px;flex-wrap:wrap">
      <div><div class="eyebrow">Tax invoice</div><h1 style="font-size:24px;margin:4px 0">${esc(s.legalName || s.name)}</h1>
        <p class="muted-sm">${[s.address, s.phone].filter(Boolean).map(esc).join(' · ')}<br>
        ${s.gstin ? `GSTIN ${esc(s.gstin)}` : '<b class="err">GSTIN not set: add it in venue settings before sending</b>'} · State ${esc(s.stateCode)}</p></div>
      <div style="text-align:right"><b>${esc(inv.number)}</b><br><span class="muted-sm">Date ${shortDate(inv.issuedOn)}${inv.bookingReference ? `<br>Booking ${esc(inv.bookingReference)}` : ''}</span></div>
    </div>
    <h3 style="margin-top:16px">Bill to</h3><p>${esc(inv.buyerName)}<br><span class="muted-sm">${inv.buyerGstin ? `GSTIN ${esc(inv.buyerGstin)} · ` : ''}State ${esc(inv.buyerStateCode)}</span></p>
    <div class="tbl"><table><tr><th>Description</th><th style="text-align:right">Qty</th><th style="text-align:right">Rate</th><th style="text-align:right">Amount</th></tr>
      ${inv.lineItems.map(l => `<tr><td>${esc(l.description)}</td><td style="text-align:right">${esc(l.quantity)}</td><td style="text-align:right">${money(l.unitPrice)}</td><td style="text-align:right">${money(Number(l.quantity) * Number(l.unitPrice))}</td></tr>`).join('')}</table></div>
    <table class="mini" style="max-width:360px;margin-left:auto;margin-top:12px">
      ${row('Taxable value', inr(inv.taxable))}
      ${interstate ? row('IGST 18%', inr(inv.igst)) : row('CGST 9%', inr(inv.cgst)) + row('SGST 9%', inr(inv.sgst))}
      ${row('Total', inr(inv.total), true)}
      ${inv.paid !== null && inv.paid !== undefined ? row('Paid', inr(inv.paid)) + row('Balance', inr(inv.balance), true) : ''}</table>
    <div class="no-print" style="display:flex;gap:8px;margin-top:16px"><button class="btn" id="inv-print" type="button">Print / save as PDF</button>
      ${inv.bookingId ? `<a class="btn ghost" href="#bookings/${esc(inv.bookingId)}">Booking sheet</a>` : ''}</div></div>`;
}
