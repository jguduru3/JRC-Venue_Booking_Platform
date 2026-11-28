import { test } from 'node:test';
import assert from 'node:assert/strict';
import { inr, esc, whenLabel, greeting, shortDate, daysBetween } from '../app/js/format.js';

test('inr uses Indian digit grouping and whole rupees', () => {
  assert.equal(inr(806648), '₹8,06,648');
  assert.equal(inr(424124.4), '₹4,24,124');
  assert.equal(inr('70800.00'), '₹70,800');
  assert.equal(inr(0), '₹0');
});

test('inr treats missing values as zero rather than printing NaN', () => {
  assert.equal(inr(null), '₹0');
  assert.equal(inr(undefined), '₹0');
});

test('esc neutralises HTML, including quotes and apostrophes', () => {
  assert.equal(esc(`<img src=x onerror="a('b')">&`), '&lt;img src=x onerror=&quot;a(&#39;b&#39;)&quot;&gt;&amp;');
  assert.equal(esc(null), '');
  assert.equal(esc(42), '42');
});

test('daysBetween counts calendar days between ISO dates', () => {
  assert.equal(daysBetween('2026-11-28', '2026-12-04'), 6);
  assert.equal(daysBetween('2026-11-28', '2026-11-28'), 0);
  assert.equal(daysBetween('2026-11-28', '2026-11-27'), -1);
});

test('whenLabel says Today, Tomorrow or in N days', () => {
  assert.equal(whenLabel('2026-11-28', '2026-11-28'), 'Today');
  assert.equal(whenLabel('2026-11-29', '2026-11-28'), 'Tomorrow');
  assert.equal(whenLabel('2026-12-04', '2026-11-28'), 'in 6 days');
  assert.equal(whenLabel('2026-11-27', '2026-11-28'), 'Today'); // a multi-day event already under way
});

test('greeting follows the time of day', () => {
  assert.equal(greeting(8), 'Good morning');
  assert.equal(greeting(13), 'Good afternoon');
  assert.equal(greeting(19), 'Good evening');
  assert.equal(greeting(2), 'Good evening');
});

test('shortDate shows day and short month', () => {
  assert.equal(shortDate('2026-12-04'), '4 Dec');
});
