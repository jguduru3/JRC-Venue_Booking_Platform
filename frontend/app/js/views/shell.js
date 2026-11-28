// App chrome from the approved design: icon rail (desktop), top bar + tab bar (phone). Only built screens appear.
import { esc } from '../format.js';
import { IGI, LOGO } from '../../assets/brand.js';

const SALES = ['OWNER', 'MANAGER', 'COORDINATOR'];

/** Screens that are connected to the API, with the roles the API allows. */
export const ROUTES = [
  { route: 'today', label: 'Today', icon: 'today', roles: [...SALES, 'ACCOUNTS'] },
  { route: 'enquiries', label: 'Enquiries', icon: 'users', roles: SALES },
  { route: 'leads', label: 'Lead follow-up', short: 'Follow-ups', icon: 'phone', roles: SALES },
  { route: 'payments', label: 'Payments', icon: 'inr', roles: ['OWNER', 'MANAGER', 'ACCOUNTS'] },
];

export function navFor(roles) {
  return ROUTES.filter(r => r.roles.some(x => roles.includes(x)));
}

export function renderRail(nav, current, user) {
  return `<a class="rl-logo" href="#today" aria-label="Home"><img src="${LOGO}" alt="JRC Conventions"></a>
    <nav class="rl-nav" aria-label="Main">${nav.map(n =>
      `<a href="#${n.route}" class="rl-i ${current === n.route ? 'on' : ''}" aria-label="${n.label}"${current === n.route ? ' aria-current="page"' : ''}>${IGI[n.icon]}<span>${n.short || n.label}</span></a>`).join('')}</nav>
    <div class="rl-bottom"><div class="rl-user"><b>${esc(user.name)}</b><small>${esc(user.roles.join(', ').toLowerCase())}</small></div>
      <button class="btn sm ghost" id="signout" type="button">Sign out</button></div>`;
}

export function renderTop(current) {
  const r = ROUTES.find(x => x.route === current);
  return current === 'today' || !r
    ? `<img class="tp-logo" src="${LOGO}" alt="JRC Conventions"><span class="spacer"></span><button class="btn sm ghost" id="signout-m" type="button">Sign out</button>`
    : `<a class="tp-b" href="#today" aria-label="Back to Today">${IGI.back}</a><b class="tp-t">${r.label}</b><span class="spacer"></span>`;
}

export function renderTabs(nav, current) {
  return nav.map(n => `<a href="#${n.route}" class="${current === n.route ? 'on' : ''}" aria-label="${n.label}">${IGI[n.icon]}<span>${n.short || n.label}</span></a>`).join('');
}
