import assert from 'node:assert/strict';
import test from 'node:test';
import { EntryAttempts, countMissingDays, dateInZone, entryBody, formatMoney,
  readBalances, readEntryValue, readIdentity } from '../src/cash-flow.ts';

test('serializes decimal amounts as exact unquoted JSON numbers and applies debit sign once', () => {
  assert.equal(entryBody('2026-12-16', 'CREDITO', '09007199254740993,123456789', 'Venda'),
    '{"date":"2026-12-16","nature":"CREDITO","value":9007199254740993.123456789,"description":"Venda"}');
  assert.match(entryBody('2026-12-16', 'DEBITO', '0,000000000001', 'Compra'), /"value":-0\.000000000001,/);
  assert.equal(entryBody('2026-12-16', 'CREDITO', '1,100', 'Venda'),
    entryBody('2026-12-16', 'CREDITO', '1.1', 'Venda'));
  for (const amount of ['0,000', '-1', '1.000,00', '2e5', '1"']) {
    assert.throws(() => entryBody('2026-12-16', 'CREDITO', amount, 'Venda'));
  }
});

test('renders large and scientific JSON decimals without floating-point conversion', () => {
  assert.equal(readEntryValue('{"value":9007199254740993.123456789}'), '9007199254740993.123456789');
  const [balance] = readBalances(
    '{"date":"2026-12-16","previousBalance":1E+22,"credits":9007199254740993.123456789,"debits":-1E-9,"balance":1.25}', false);
  assert.equal(formatMoney(balance.previousBalance), 'R$ 10.000.000.000.000.000.000.000,00');
  assert.equal(formatMoney(balance.credits), 'R$ 9.007.199.254.740.993,123456789');
  assert.equal(formatMoney(balance.debits), '-R$ 0,000000001');
});

test('keeps an uncertain entry key when retried and isolates it by user and request', () => {
  const ledger = new EntryAttempts();
  let index = 0;
  const generate = () => 'key-' + ++index;
  assert.equal(ledger.keyFor('employee', 'credit', generate), 'key-1');
  assert.equal(ledger.keyFor('employee', 'credit', generate), 'key-1');
  assert.equal(ledger.keyFor('employee', 'debit', generate), 'key-2');
  assert.equal(ledger.keyFor('accountant', 'credit', generate), 'key-3');
  ledger.complete('employee', 'credit');
  assert.equal(ledger.keyFor('employee', 'credit', generate), 'key-4');
});

test('counts missing dates over an inclusive period and uses the financial time zone', () => {
  assert.equal(countMissingDays('2026-12-15', '2026-12-18', [
    { date: '2026-12-15' }, { date: '2026-12-17' }, { date: '2026-12-17' },
  ]), 2);
  assert.equal(dateInZone(new Date('2026-12-16T02:59:59Z'), 'America/Sao_Paulo'), '2026-12-15');
});

test('reads the existing JWT profile for UI visibility and rejects unknown profiles', () => {
  const token = (profile) => 'header.' + Buffer.from(JSON.stringify({ sub: 'user', profile })).toString('base64url') + '.sig';
  assert.deepEqual(readIdentity(token('CONTADOR')), { subject: 'user', profile: 'CONTADOR' });
  assert.throws(() => readIdentity(token('SERVICE')));
});
