// Sign-in page. 'dev' = local profile token issuer; any other mode needs a real identity provider.
import { esc } from '../format.js';
import { LOGO } from '../../assets/brand.js';

export const STAFF_ROLES = [
  { value: 'OWNER', label: 'Owner' }, { value: 'MANAGER', label: 'Manager' }, { value: 'COORDINATOR', label: 'Coordinator' },
  { value: 'ACCOUNTS', label: 'Accounts' }, { value: 'MAINTENANCE', label: 'Maintenance' }, { value: 'VALET', label: 'Valet' },
  { value: 'KITCHEN', label: 'Kitchen' },
];

export function renderLogin(mode, error = '') {
  const err = error ? `<p class="err" role="alert">${esc(error)}</p>` : '';
  const body = mode === 'dev'
    ? `<p class="sub">Local development sign-in. Production uses your organisation's identity provider.</p>
      <form id="login-form" novalidate>
        <label class="f">Venue code<input type="text" name="tenantSlug" value="jrc" required autocomplete="organization"></label>
        <label class="f">Role<select name="role">${STAFF_ROLES.map(r => `<option value="${r.value}">${r.label}</option>`).join('')}</select></label>
        <label class="f">Your name<input type="text" name="name" required autocomplete="name"></label>
        ${err}<button class="btn" type="submit" style="width:100%;justify-content:center">Sign in</button>
      </form>`
    : `<p class="sub">Sign-in is not configured for this deployment. Ask your administrator to connect the identity provider.</p>${err}`;
  return `<div class="login-wrap"><div class="card login-card"><img class="logo" src="${LOGO}" alt="JRC Conventions & Trade Fairs"><h1>Sign in</h1>${body}</div></div>`;
}
