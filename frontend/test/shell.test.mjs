import { test } from 'node:test';
import assert from 'node:assert/strict';
import { navFor, renderRail, renderTop, renderTabs } from '../app/js/views/shell.js';

test('navigation lists only the screens the role may open', () => {
  assert.deepEqual(navFor(['OWNER']).map(n => n.route), ['today', 'enquiries', 'leads', 'payments']);
  assert.deepEqual(navFor(['ACCOUNTS']).map(n => n.route), ['today', 'payments']);
  assert.deepEqual(navFor(['COORDINATOR']).map(n => n.route), ['today', 'enquiries', 'leads']);
  assert.deepEqual(navFor(['KITCHEN']).map(n => n.route), []);
});

test('desktop rail marks the current screen and shows who is signed in', () => {
  const html = renderRail(navFor(['OWNER']), 'enquiries', { name: '<i>Prasad</i>', roles: ['OWNER'] });
  assert.match(html, /<a href="#enquiries" class="rl-i on"/);
  assert.match(html, /<a href="#today" class="rl-i "/);
  assert.match(html, /&lt;i&gt;Prasad&lt;\/i&gt;/);
  assert.match(html, /id="signout"/);
});

test('rail links keep an accessible name when the rail collapses to icons', () => {
  const html = renderRail(navFor(['OWNER']), 'today', { name: 'x', roles: ['OWNER'] });
  assert.match(html, /<a href="#enquiries" class="rl-i " aria-label="Enquiries"/);
  assert.match(html, /aria-current="page"/);
});

test('phone top bar shows the screen title; tab bar repeats the routes', () => {
  assert.match(renderTop('leads'), /<b class="tp-t">Lead follow-up<\/b>/);
  assert.match(renderTop('today'), /class="tp-logo"/);
  const tabs = renderTabs(navFor(['OWNER']), 'today');
  assert.match(tabs, /href="#today" class="on"/);
  assert.equal((tabs.match(/<a /g) || []).length, 4);
});

test('no demo-only social features in the shell', () => {
  const html = renderRail(navFor(['OWNER']), 'today', { name: 'x', roles: ['OWNER'] }) + renderTop('today') + renderTabs(navFor(['OWNER']), 'today');
  assert.doesNotMatch(html, /explore|activity|igCreate|story|likes|setLang/i);
});
