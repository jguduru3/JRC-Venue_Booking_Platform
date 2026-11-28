import { test } from 'node:test';
import assert from 'node:assert/strict';
import { renderLogin, STAFF_ROLES } from '../app/js/views/login.js';

test('local development sign-in asks for venue and staff role, never a password', () => {
  const html = renderLogin('dev');
  assert.match(html, /name="tenantSlug"/);
  assert.match(html, /name="role"/);
  assert.doesNotMatch(html, /type="password"/);
  assert.match(html, /Local development sign-in/);
});

test('offers staff roles only (customers have their own app)', () => {
  assert.deepEqual(STAFF_ROLES.map(r => r.value), ['OWNER', 'MANAGER', 'COORDINATOR', 'ACCOUNTS', 'MAINTENANCE', 'VALET', 'KITCHEN']);
  assert.doesNotMatch(renderLogin('dev'), /CUSTOMER/);
});

test('without a configured provider the page says so instead of faking a login', () => {
  const html = renderLogin('identity-platform');
  assert.match(html, /not configured/i);
  assert.doesNotMatch(html, /<form/);
});

test('sign-in errors are shown escaped', () => {
  assert.match(renderLogin('dev', '<b>Unknown venue</b>'), /&lt;b&gt;Unknown venue&lt;\/b&gt;/);
});
