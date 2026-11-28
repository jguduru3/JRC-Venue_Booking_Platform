import { test } from 'node:test';
import assert from 'node:assert/strict';
import { Session, decodeClaims } from '../app/js/auth.js';

function jwt(claims) {
  const b64 = o => Buffer.from(JSON.stringify(o)).toString('base64url');
  return `${b64({ alg: 'HS256' })}.${b64(claims)}.sig`;
}

function memoryStore() {
  const m = new Map();
  return { getItem: k => (m.has(k) ? m.get(k) : null), setItem: (k, v) => m.set(k, String(v)), removeItem: k => m.delete(k) };
}

const NOW = Date.UTC(2026, 10, 28, 12, 0, 0);
const claims = { sub: 'owner@jrc', name: 'Prasad Rao', roles: ['OWNER'], tenant_id: 't-1', exp: NOW / 1000 + 3600 };

test('decodeClaims reads a base64url JWT payload, including non-ASCII names', () => {
  assert.deepEqual(decodeClaims(jwt({ name: 'ప్రసాద్', roles: ['MANAGER'] })), { name: 'ప్రసాద్', roles: ['MANAGER'] });
});

test('decodeClaims rejects something that is not a JWT', () => {
  assert.throws(() => decodeClaims('nope'));
});

test('a session exposes who is signed in and their roles', () => {
  const s = new Session(memoryStore(), () => NOW);
  s.start(jwt(claims));
  assert.equal(s.isSignedIn(), true);
  assert.equal(s.user().name, 'Prasad Rao');
  assert.equal(s.hasRole('OWNER'), true);
  assert.equal(s.hasAnyRole('MANAGER', 'COORDINATOR'), false);
  assert.equal(s.token(), jwt(claims));
});

test('an expired token is not a session and is cleared', () => {
  const store = memoryStore();
  const s = new Session(store, () => NOW);
  s.start(jwt({ ...claims, exp: NOW / 1000 - 1 }));
  assert.equal(s.isSignedIn(), false);
  assert.equal(s.token(), null);
});

test('a session survives a page reload through the store, and sign-out clears it', () => {
  const store = memoryStore();
  new Session(store, () => NOW).start(jwt(claims));
  const reloaded = new Session(store, () => NOW);
  assert.equal(reloaded.isSignedIn(), true);
  reloaded.end();
  assert.equal(new Session(store, () => NOW).isSignedIn(), false);
});

test('customers cannot use the staff app', () => {
  const s = new Session(memoryStore(), () => NOW);
  assert.throws(() => s.start(jwt({ ...claims, roles: ['CUSTOMER'] })), /staff/i);
  assert.equal(s.isSignedIn(), false);
});
