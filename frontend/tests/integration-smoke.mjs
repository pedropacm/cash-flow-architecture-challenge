import assert from 'node:assert/strict';
import { countMissingDays, dateInZone, entryBody, formatMoney, readBalances, readEntryValue, readIdentity } from '../src/cash-flow.ts';

const origin = process.env.FRONTEND_ORIGIN ?? `http://127.0.0.1:${process.env.FRONTEND_PORT ?? '8080'}`;
const baseReport = '/api/v1/financial-balance/report';
const request = (path, init = {}) => fetch(origin + path, {
  ...init, headers: { Connection: 'close', ...init.headers }, signal: AbortSignal.timeout(10_000),
});
const bearer = (token) => ({ Authorization: 'Bearer ' + token });

async function login(login, password) {
  assert.ok(password, 'Set the demo password before running the smoke test');
  const result = await request('/api/v1/user/login', { method: 'POST',
    headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ login, password }) });
  assert.equal(result.status, 200);
  return (await result.json()).accessToken;
}

async function expectReport(token) {
  let result;
  for (let attempt = 0; attempt < 30; attempt++) {
    result = await request(baseReport + '/d1', { headers: bearer(token) });
    if (result.status !== 404) break;
    await result.body?.cancel();
    await new Promise(resolve => setTimeout(resolve, 1000));
  }
  assert.equal(result.status, 200);
  const [report] = readBalances(await result.text(), false);
  assert.equal(report.date, process.env.FINANCIAL_START_DATE);
  if (process.env.SMOKE_EXPECT_DEMO_HISTORY === '1') {
    assert.equal(formatMoney(report.previousBalance), 'R$ 0,00');
    assert.equal(formatMoney(report.credits), 'R$ 125,50');
    assert.equal(formatMoney(report.debits), '-R$ 25,25');
    assert.equal(formatMoney(report.balance), 'R$ 100,25');
  }
  return report;
}

if (process.env.SMOKE_OFFLINE_TOKEN) {
  await expectReport(process.env.SMOKE_OFFLINE_TOKEN);
  const unavailable = await request('/api/v1/user/login', { method: 'POST' });
  assert.ok([502, 503, 504].includes(unavailable.status), 'Expected an upstream availability error');
  console.log('Report remained accessible while Entries was offline.');
} else {
  const page = await request('/');
  assert.equal(page.status, 200);
  const html = await page.text();
  assert.match(html, /lang="pt-BR"/);
  const bundle = html.match(/src="(main[^"]*\.js)"/)?.[1];
  assert.ok(bundle);
  assert.equal((await request('/' + bundle)).status, 200);

  const { timeZone } = await (await request('/financial-calendar.json')).json();
  const today = dateInZone(new Date(), timeZone);
  assert.equal((await request('/internal/v1/auth/token', { method: 'POST' })).status, 404);
  assert.equal((await request('/internal/v1/financial-days/' + today + '/closure', { method: 'PUT' })).status, 404);
  assert.equal((await request(baseReport + '/d1')).status, 401);

  const employee = await login('funcionario', process.env.DEMO_EMPLOYEE_PASSWORD);
  const accountant = await login('contador', process.env.DEMO_ACCOUNTANT_PASSWORD);
  const manager = await login('gestor', process.env.DEMO_MANAGER_PASSWORD);
  assert.equal(readIdentity(employee).profile, 'FUNCIONARIO');
  assert.equal(readIdentity(accountant).profile, 'CONTADOR');
  assert.equal(readIdentity(manager).profile, 'GESTOR');
  assert.equal((await request(baseReport + '/d1', { headers: bearer(employee) })).status, 403);

  const post = (token, key, body) => request('/api/v1/financial-entry', { method: 'POST',
    headers: { ...bearer(token), 'Content-Type': 'application/json', 'Idempotency-Key': key }, body });
  const key = crypto.randomUUID();
  const credit = entryBody(today, 'CREDITO', '9007199254740993,123456789', 'Recebimento de venda');
  assert.equal((await post(manager, key, credit)).status, 403);
  const first = await post(employee, key, credit);
  assert.equal(first.status, 201);
  assert.equal(readEntryValue(await first.text()), '9007199254740993.123456789');
  const replay = await post(employee, key, credit);
  assert.equal(replay.status, 201);
  assert.equal(first.headers.get('Location'), replay.headers.get('Location'));
  assert.equal((await post(employee, key, entryBody(today, 'CREDITO', '2,25', 'Recebimento de venda'))).status, 409);
  const debit = await post(accountant, crypto.randomUUID(), entryBody(today, 'DEBITO', '0,000000123', 'Compra de insumos'));
  assert.equal(debit.status, 201);
  assert.equal(formatMoney(readEntryValue(await debit.text())), '-R$ 0,000000123');
  await expectReport(manager);

  const startDate = process.env.FINANCIAL_START_DATE;
  const result = await request(baseReport + '/period?' + new URLSearchParams({ startDate, endDate: today }),
    { headers: bearer(accountant) });
  assert.equal(result.status, 200);
  const rows = readBalances(await result.text(), true);
  assert.equal(countMissingDays(startDate, today, rows), 1);
  console.log('Same-origin login, roles, entries, decimal precision, replay, internal route isolation and reports passed.');
}
