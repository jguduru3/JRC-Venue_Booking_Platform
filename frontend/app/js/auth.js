// Signed-in session. The token lives in sessionStorage (cleared when the tab closes), never in a cookie or URL.
// Production tokens come from Google Identity Platform; in local development from POST /api/dev/token.

const KEY = 'venueops.token';
const STAFF = ['OWNER', 'MANAGER', 'COORDINATOR', 'ACCOUNTS', 'MAINTENANCE', 'VALET', 'KITCHEN', 'PLATFORM_ADMIN'];

/** Payload of a JWT (no signature check: the server verifies every request). */
export function decodeClaims(token) {
  const parts = String(token).split('.');
  if (parts.length !== 3) throw new Error('Not a JWT');
  const b64 = parts[1].replace(/-/g, '+').replace(/_/g, '/');
  const bin = atob(b64 + '='.repeat((4 - (b64.length % 4)) % 4));
  return JSON.parse(new TextDecoder().decode(Uint8Array.from(bin, c => c.charCodeAt(0))));
}

export class Session {
  /** @param store Storage-like ({getItem,setItem,removeItem}); @param now () => epoch ms */
  constructor(store, now = Date.now) {
    this.store = store;
    this.now = now;
  }

  start(token) {
    const c = decodeClaims(token);
    if (!(c.roles || []).some(r => STAFF.includes(r))) {
      throw new Error('This app is for venue staff. Customers use the customer app.');
    }
    this.store.setItem(KEY, token);
  }

  end() {
    this.store.removeItem(KEY);
  }

  /** The current token, or null when absent or expired (an expired token is cleared). */
  token() {
    const t = this.store.getItem(KEY);
    if (!t) return null;
    try {
      const { exp } = decodeClaims(t);
      if (exp && exp * 1000 <= this.now()) { this.end(); return null; }
      return t;
    } catch {
      this.end();
      return null;
    }
  }

  isSignedIn() {
    return this.token() !== null;
  }

  user() {
    const t = this.token();
    if (!t) return null;
    const c = decodeClaims(t);
    return { id: c.sub, name: c.name || c.email || c.sub, email: c.email, roles: c.roles || [], tenantId: c.tenant_id };
  }

  hasRole(role) {
    return (this.user()?.roles || []).includes(role);
  }

  hasAnyRole(...roles) {
    return roles.some(r => this.hasRole(r));
  }
}
