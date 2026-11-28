import { test } from 'node:test';
import assert from 'node:assert/strict';
import {
  MODES, validatePayment, toPaymentRequest, collectionsByMode, renderPaymentsPage, renderPaymentForm, renderInvoice,
} from '../app/js/views/payments.js';

// GET /api/payments/outstanding (PaymentService.Outstanding)
const outstanding = {
  totalOutstanding: 424124, overdueCount: 1,
  rows: [
    { bookingId: 'b1', reference: 'BK-00001', customerName: 'Naresh Yadav', eventDate: '2026-12-04', total: 806648, paid: 403324,
      balance: 403324, nextDue: { seq: 2, label: 'Second instalment (50%)', dueDate: '2026-11-20', amount: 403324, outstanding: 201662, state: 'OVERDUE' }, overdue: true },
    { bookingId: 'b2', reference: 'BK-00002', customerName: 'Anusha Varma', eventDate: '2026-12-11', total: 70800, paid: 50000,
      balance: 20800, nextDue: { seq: 3, label: 'Balance (25%)', dueDate: '2026-12-08', amount: 17700, outstanding: 17700, state: 'DUE' }, overdue: false },
  ],
};
// GET /api/payments?from&to (PaymentController.PaymentView)
const month = [
  { id: 'p1', bookingId: 'b1', amount: 403324, mode: 'UPI', reference: 'UTR-1', paidOn: '2026-11-05', receivedBy: 'Prasad', receiptNo: 'RCPT/2026-27/00001' },
  { id: 'p2', bookingId: 'b2', amount: 50000, mode: 'BANK_TRANSFER', reference: 'NEFT-2', paidOn: '2026-11-12', receivedBy: 'Prasad', receiptNo: 'RCPT/2026-27/00002' },
  { id: 'p3', bookingId: 'b2', amount: 1000, mode: 'UPI', reference: 'UTR-3', paidOn: '2026-11-20', receivedBy: 'Prasad', receiptNo: 'RCPT/2026-27/00003' },
];

test('manual payment modes exclude the online gateway (it records itself)', () => {
  assert.deepEqual(MODES.map(m => m.value), ['UPI', 'BANK_TRANSFER', 'CASH', 'CARD', 'CHEQUE']);
});

test('payment validation mirrors the server: positive, within balance, reference unless cash', () => {
  assert.deepEqual(validatePayment({ amount: '0', mode: 'UPI', reference: '' }, 20800), {
    amount: 'Enter an amount above zero', reference: 'Enter the UTR, cheque or transaction number',
  });
  assert.deepEqual(validatePayment({ amount: '20801', mode: 'CASH', reference: '' }, 20800), { amount: 'More than the balance of ₹20,800' });
  assert.deepEqual(validatePayment({ amount: '20800', mode: 'CASH', reference: '' }, 20800), {});
  assert.deepEqual(validatePayment({ amount: '500.50', mode: 'CHEQUE', reference: ' 004512 ' }, 20800), {});
});

test('form values become the API request', () => {
  assert.deepEqual(toPaymentRequest({ amount: '17700', mode: 'UPI', reference: ' UTR-9 ' }), { amount: 17700, mode: 'UPI', reference: 'UTR-9' });
  assert.deepEqual(toPaymentRequest({ amount: '100', mode: 'CASH', reference: '' }), { amount: 100, mode: 'CASH', reference: null });
});

test('collections are totalled by mode, largest first', () => {
  assert.deepEqual(collectionsByMode(month), [{ mode: 'UPI', label: 'UPI', total: 404324, count: 2 }, { mode: 'BANK_TRANSFER', label: 'Bank transfer', total: 50000, count: 1 }]);
});

test('payments page: totals, overdue first, actions per booking', () => {
  const html = renderPaymentsPage(outstanding, month);
  for (const s of ['₹4,24,124', '1 overdue', '₹4,54,324', '3 payments', 'Naresh Yadav', 'BK-00001', '₹2,01,662', 'Overdue', 'Bank transfer']) {
    assert.ok(html.includes(s), `missing ${s}`);
  }
  assert.match(html, /data-pay="b1"/);
  assert.match(html, /data-invoice="b2"/);
  assert.ok(html.indexOf('Naresh Yadav') < html.indexOf('Anusha Varma'));
});

test('nothing outstanding says so', () => {
  assert.match(renderPaymentsPage({ totalOutstanding: 0, overdueCount: 0, rows: [] }, []), /Nothing outstanding/);
});

test('payment form defaults to what is due now and shows the balance', () => {
  const html = renderPaymentForm(outstanding.rows[1]);
  assert.match(html, /name="amount"[^>]*value="17700"/);
  assert.match(html, /Balance ₹20,800/);
  assert.match(html, /Anusha Varma/);
});

// POST /api/bookings/{id}/invoice (InvoiceView)
const invoice = {
  id: 'i1', number: 'JRC/2026-27/0001', issuedOn: '2026-11-28', bookingId: 'b1', bookingReference: 'BK-00001', stallId: null,
  seller: { name: 'JRC Conventions & Trade Fairs', legalName: 'JRC Conventions Pvt Ltd', gstin: '36AAACJ1234K1Z5', stateCode: '36', address: 'Hyderabad', phone: '9848000000' },
  buyerName: 'Naresh Yadav', buyerGstin: null, buyerStateCode: '36',
  lineItems: [{ code: 'HALL', description: 'Hall rent', quantity: 1, unitPrice: 150000 }, { code: 'DISC', description: 'In-house package discount', quantity: 1, unitPrice: -38400 }],
  taxable: 683600, cgst: 61524, sgst: 61524, igst: 0, total: 806648, paid: 403324, balance: 403324,
};

test('in-state invoice shows CGST and SGST, seller GSTIN, paid and balance', () => {
  const html = renderInvoice(invoice);
  for (const s of ['Tax invoice', 'JRC/2026-27/0001', 'BK-00001', 'JRC Conventions Pvt Ltd', '36AAACJ1234K1Z5', 'CGST 9%', 'SGST 9%', '₹61,524', '₹8,06,648', 'Paid', 'Balance', '−₹38,400']) {
    assert.ok(html.includes(s), `missing ${s}`);
  }
  assert.doesNotMatch(html, /IGST/);
});

test('inter-state invoice shows IGST only; unregistered seller is flagged, not faked', () => {
  const html = renderInvoice({ ...invoice, cgst: 0, sgst: 0, igst: 123048, buyerGstin: '29AAACT1234F1Z2', buyerStateCode: '29',
    seller: { ...invoice.seller, gstin: null } });
  assert.match(html, /IGST 18%/);
  assert.doesNotMatch(html, /CGST/);
  assert.match(html, /29AAACT1234F1Z2/);
  assert.match(html, /GSTIN not set/);
});
