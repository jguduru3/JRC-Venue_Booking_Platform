// Today: the owner's/manager's start screen. Renders GET /api/reports/today (ReportService.Today). Pure: data in, HTML out.
import { inr, esc, whenLabel, greeting, shortDate, longDate } from '../format.js';
import { IGI, IGART } from '../../assets/brand.js';

const SALES = ['OWNER', 'MANAGER', 'COORDINATOR'];
const ADMINS = ['OWNER', 'MANAGER'];
const FINANCE = ['OWNER', 'MANAGER', 'ACCOUNTS'];
const STAFF = ['OWNER', 'MANAGER', 'COORDINATOR', 'ACCOUNTS', 'MAINTENANCE', 'VALET', 'KITCHEN'];

const ACTIONS = [
  { id: 'enquiry', icon: 'users', label: 'Enquiry', href: '#enquiries/new', roles: SALES },
  { id: 'block', icon: 'cal', label: 'Block date', href: '#venue', roles: ADMINS },
  { id: 'payment', icon: 'inr', label: 'Payment', href: '#payments', roles: FINANCE },
  { id: 'issue', icon: 'tool', label: 'Issue', href: '#maintenance', roles: STAFF },
];

/** Shortcuts the signed-in roles are allowed to use (mirrors the API's role checks). */
export function quickActions(roles) {
  return ACTIONS.filter(a => a.roles.some(r => roles.includes(r)));
}

const bar = (pct, cls = '') => `<span class="td-bar ${cls}"><i style="width:${Math.max(0, Math.min(100, pct))}%"></i></span>`;
const icon = name => IGI[name] || '';

function hero(e, today) {
  if (!e) return `<section class="td-hero"><div class="td-hc"><p class="td-k">No upcoming events</p></div></section>`;
  const due = e.nextDue;
  return `<section class="td-hero" style="--art:url('${IGART.storym}')"><div class="td-hc">
    <p class="td-k"><span class="live"></span>Next event · ${whenLabel(e.date, today)}</p>
    <h2 class="td-hn">${esc(e.customerName)}</h2>
    <p class="td-hm">${esc(e.eventType)} · ${shortDate(e.date)}${e.days > 1 ? ` · ${e.days} days` : ''} · ${esc(e.reference)}</p>
    <div class="td-tags"><span>${icon('hall')}${esc(e.hallName)}</span><span>${icon('users')}${e.guests} guests</span><span>${icon('inr')}${inr(e.total)}</span></div>
    <div class="td-meters">
      <div><p><span>Vendor readiness</span><b>${e.readinessPct}%</b></p>${bar(e.readinessPct)}</div>
      <div><p><span>Payment received</span><b>${e.paidPct}%</b></p>${bar(e.paidPct, 'g')}
        <small>${due ? `Next ${inr(due.outstanding)} · ${shortDate(due.dueDate)}` : 'Fully paid'}</small></div>
    </div>
    <div class="td-ha"><a class="btn" href="#bookings/${esc(e.bookingId)}">Booking sheet</a></div>
  </div></section>`;
}

function kpis(k) {
  const cards = [
    ['Confirmed · next 90 days', inr(k.confirmedNext90), `${k.confirmedNext90Count} events`, '', '#venue'],
    ['Collected this month', inr(k.collectedThisMonth), `${k.paymentsThisMonth} payments`, '', '#payments'],
    ['Outstanding', inr(k.outstanding), k.overdueInstalments ? `${k.overdueInstalments} overdue` : 'None overdue',
      k.overdueInstalments ? 'bad' : '', '#payments'],
    ['Hall occupancy · 30 days', `${k.occupancy30Pct}%`, `${k.busyHallDays30} hall-days booked`, '', '#venue'],
    ['New enquiries · 7 days', String(k.newEnquiries7d), k.overdueFollowUps ? `${k.overdueFollowUps} follow-ups overdue` : 'All followed up',
      k.overdueFollowUps ? 'bad' : '', '#leads'],
  ];
  return `<div class="td-kpis">${cards.map(([l, v, s, c, href]) =>
    `<a class="card kpi td-kpi" href="${href}"><span class="lbl">${l}</span><span class="num">${v}</span><span class="dl ${c}">${s}</span></a>`).join('')}</div>`;
}

const ATTENTION_ICON = { FOLLOW_UP: 'phone', ISSUE: 'tool', PAYMENT: 'inr' };
const ATTENTION_ACTION = { CALL: ['Call', '#leads'], ASSIGN: ['Assign', '#maintenance'], REMIND: ['Remind', '#payments'] };

function attention(items) {
  const rows = items.slice(0, 5).map(x => {
    const [label, href] = ATTENTION_ACTION[x.action] || ['Open', '#'];
    return `<div class="td-row"><span class="td-ic">${icon(ATTENTION_ICON[x.kind])}</span>
      <span class="td-t"><b>${esc(x.title)}</b><small>${esc(x.subtitle)}</small></span>
      <a class="btn sm" href="${href}">${label}</a></div>`;
  }).join('');
  return `<section class="card td-card"><header class="td-h"><h3>Needs attention <em>${items.length}</em></h3></header>
    ${rows || '<p class="td-empty">All clear — nothing needs you right now.</p>'}</section>`;
}

function halls(list) {
  const art = [IGART.chand, IGART.mandap, IGART.toran];
  return `<section class="card td-card"><header class="td-h"><h3>Halls today</h3><a href="#venue">Calendar</a></header><div class="td-halls">
    ${list.map((h, i) => {
      const occ = h.occupancies[0];
      return `<a class="td-hall" href="#venue" style="--art:url('${art[i % 3]}')"><span class="st ${h.free ? '' : 'on'}">${h.free ? 'Free' : 'In use'}</span>
        <b>${esc(h.hallName)}</b><small>${h.capacity.toLocaleString('en-IN')} guests</small><em>${occ ? esc(occ.label) : 'Open'}</em></a>`;
    }).join('')}</div></section>`;
}

function upcoming(list) {
  return `<section class="card td-card"><header class="td-h"><h3>Coming up</h3><a href="#venue">All events</a></header>
    ${list.map(e => {
      const [day, mon] = shortDate(e.date).split(' ');
      return `<a class="td-ev" href="#bookings/${esc(e.bookingId)}"><span class="td-date"><b>${day}</b>${mon}</span>
        <span class="td-t"><b>${esc(e.customerName)}${e.corporate ? ' <i class="cp">Corporate</i>' : ''}</b>
        <small>${esc(e.eventType)} · ${esc(e.hallName)} · ${e.guests} guests</small></span>
        <span class="td-v"><b>${inr(e.total)}</b>${bar(e.paidPct, 'g sm')}<small>${e.paidPct}% paid</small></span></a>`;
    }).join('') || '<p class="td-empty">Nothing else booked yet.</p>'}</section>`;
}

const STAGES = [['NEW', 'New'], ['CONTACTED', 'Contacted'], ['FOLLOW_UP', 'Follow-up'], ['INTERESTED', 'Interested'], ['WON', 'Won']];

function pipeline(p) {
  const counts = STAGES.map(([s]) => p[s] || 0);
  const max = Math.max(...counts, 1);
  const total = Object.values(p).reduce((a, n) => a + n, 0);
  const open = counts.slice(0, 4).reduce((a, n) => a + n, 0);
  return `<section class="card td-card"><header class="td-h"><h3>Sales pipeline</h3><a href="#leads">Follow-ups</a></header>
    <div class="td-pipe">${STAGES.map(([s, label], i) =>
      `<a href="#leads" class="${s === 'WON' ? 'won' : ''}"><span class="pb" style="height:${18 + (counts[i] / max) * 62}px"></span><b>${counts[i]}</b><small>${label}</small></a>`).join('')}</div>
    <p class="td-note">${open} open enquiries · conversion <b>${Math.round(((p.WON || 0) / Math.max(1, total)) * 100)}%</b></p></section>`;
}

/** Line chart of weekly counts. Scale never collapses to zero, so an empty venue still draws a flat line. */
export function lineChart(weeks) {
  const W = 520, H = 170, pad = { l: 28, r: 10, t: 10, b: 22 };
  const vals = weeks.map(w => w.count);
  const max = Math.max(5, Math.ceil(Math.max(...vals) / 5) * 5);
  const step = (W - pad.l - pad.r) / Math.max(1, vals.length - 1);
  const x = i => pad.l + i * step;
  const y = v => H - pad.b - (v / max) * (H - pad.t - pad.b);
  const pts = vals.map((v, i) => `${x(i).toFixed(1)},${y(v).toFixed(1)}`);
  let grid = '';
  for (let v = 0; v <= max; v += max / 5) {
    grid += `<line x1="${pad.l}" x2="${W - pad.r}" y1="${y(v)}" y2="${y(v)}" stroke="var(--line2)"/><text x="${pad.l - 6}" y="${y(v) + 4}" text-anchor="end" font-size="10" fill="var(--muted)">${v}</text>`;
  }
  weeks.forEach((w, i) => {
    if (i % 2 === 1 || i === weeks.length - 1) grid += `<text x="${x(i)}" y="${H - 6}" text-anchor="middle" font-size="10" fill="var(--muted)">${shortDate(w.weekStart)}</text>`;
  });
  const last = vals.length - 1;
  return `<svg viewBox="0 0 ${W} ${H}" role="img" aria-label="Enquiries per week" data-points="${pts.join(' ')}">${grid}
    <path d="M${pts.join('L')}L${x(last)},${y(0)}L${x(0)},${y(0)}Z" fill="var(--c1)" opacity=".08"/>
    <polyline points="${pts.join(' ')}" fill="none" stroke="var(--c1)" stroke-width="2" stroke-linejoin="round"/>
    <circle cx="${x(last)}" cy="${y(vals[last])}" r="4" fill="var(--c1)" stroke="var(--surface)" stroke-width="2"/>
    <text x="${x(last) - 6}" y="${y(vals[last]) - 9}" text-anchor="end" font-size="11" font-weight="600" fill="var(--ink)">${vals[last]}</text></svg>`;
}

function trend(weeks) {
  return `<section class="card td-card"><header class="td-h"><h3>Enquiries per week</h3></header><div class="chart">${lineChart(weeks)}</div></section>`;
}

export function renderToday(d, user, now = new Date()) {
  return `<div class="td">
    <header class="td-top"><div><p class="td-date-l">${longDate(d.date)}</p>
      <h1 class="td-g">${greeting(now.getHours())}, <em>${esc(user.name)}</em></h1></div></header>
    <div class="td-quick">${quickActions(user.roles).map(a => `<a href="${a.href}"><span>${icon(a.icon)}</span>${a.label}</a>`).join('')}</div>
    <div class="td-grid">
      <div class="td-a">${hero(d.nextEvent, d.date)}</div>
      <div class="td-k">${kpis(d.kpis)}</div>
      <div class="td-b">${attention(d.attention)}</div>
      <div class="td-c">${halls(d.hallsToday)}</div>
      <div class="td-d">${upcoming(d.upcoming)}</div>
      <div class="td-e">${pipeline(d.pipeline)}</div>
      <div class="td-f">${trend(d.enquiriesPerWeek || [])}</div>
    </div></div>`;
}
