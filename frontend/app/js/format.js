// Pure formatting helpers (no DOM). Dates are ISO yyyy-mm-dd strings as sent by the API.

const INR = new Intl.NumberFormat('en-IN', { maximumFractionDigits: 0 });
const SHORT = new Intl.DateTimeFormat('en-IN', { day: 'numeric', month: 'short', timeZone: 'UTC' });
const LONG = new Intl.DateTimeFormat('en-IN', { weekday: 'long', day: 'numeric', month: 'long', timeZone: 'UTC' });

/** ₹ with Indian grouping, whole rupees. Missing values show as ₹0. */
export function inr(n) {
  const v = Number(n);
  return '₹' + INR.format(Number.isFinite(v) ? Math.round(v) : 0);
}

const ESC = { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' };
/** Escape any value for HTML text or a quoted attribute. */
export function esc(s) {
  return s === null || s === undefined ? '' : String(s).replace(/[&<>"']/g, c => ESC[c]);
}

const utc = iso => Date.UTC(+iso.slice(0, 4), +iso.slice(5, 7) - 1, +iso.slice(8, 10));

/** Whole calendar days from `fromIso` to `toIso`. */
export function daysBetween(fromIso, toIso) {
  return Math.round((utc(toIso) - utc(fromIso)) / 86_400_000);
}

export function whenLabel(dateIso, todayIso) {
  const n = daysBetween(todayIso, dateIso);
  return n <= 0 ? 'Today' : n === 1 ? 'Tomorrow' : `in ${n} days`;
}

export function greeting(hour) {
  return hour >= 5 && hour < 12 ? 'Good morning' : hour >= 12 && hour < 17 ? 'Good afternoon' : 'Good evening';
}

export function shortDate(iso) {
  return iso ? SHORT.format(utc(iso)) : '—';
}

export function longDate(iso) {
  return LONG.format(utc(iso));
}
