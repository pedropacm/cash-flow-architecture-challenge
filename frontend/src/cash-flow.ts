import { LosslessNumber, isLosslessNumber, parse, stringify } from 'lossless-json';

export type Nature = 'CREDITO' | 'DEBITO';
export type Profile = 'FUNCIONARIO' | 'CONTADOR' | 'GESTOR';

export interface Balance {
  date: string;
  previousBalance: string;
  credits: string;
  debits: string;
  balance: string;
}

export function entryBody(date: string, nature: Nature, amount: string, description: string): string {
  const normalized = amount.trim().replace(',', '.');
  if (!/^\d+(\.\d+)?$/.test(normalized) || !/[1-9]/.test(normalized)) {
    throw new Error('Informe um valor maior que zero, como 125,50.');
  }
  const withoutLeadingZeros = normalized.replace(/^0+(?=\d)/, '');
  const value = withoutLeadingZeros.includes('.') ? withoutLeadingZeros.replace(/0+$/, '').replace(/\.$/, '')
    : withoutLeadingZeros;
  return stringify({ date, nature, value: new LosslessNumber(nature === 'DEBITO' ? '-' + value : value),
    description: description.trim() })!;
}

function record(value: unknown): Record<string, unknown> {
  if (!value || typeof value !== 'object' || Array.isArray(value)) throw new Error('Invalid API response');
  return value as Record<string, unknown>;
}

function decimal(value: unknown): string {
  if (!isLosslessNumber(value)) throw new Error('Expected an exact JSON number');
  return value.value;
}

export function readEntryValue(body: string): string {
  return decimal(record(parse(body))['value']);
}

export function readBalances(body: string, period: boolean): Balance[] {
  const parsed: unknown = parse(body);
  const rows = period ? parsed : [parsed];
  if (!Array.isArray(rows)) throw new Error('Expected a list of daily balances');
  return rows.map(row => {
    const item = record(row);
    const date = item['date'];
    if (typeof date !== 'string' || !/^\d{4}-\d{2}-\d{2}$/.test(date)) throw new Error('Invalid balance date');
    return {
      date,
      previousBalance: decimal(item['previousBalance']),
      credits: decimal(item['credits']),
      debits: decimal(item['debits']),
      balance: decimal(item['balance']),
    };
  });
}

export function formatMoney(value: string): string {
  const match = /^(-?)(\d+)(?:\.(\d+))?(?:[Ee]([+-]?\d+))?$/.exec(value);
  if (!match) throw new Error('Invalid decimal');
  const [, sign, integer, fraction = '', exponent = '0'] = match;
  // The exponent shifts the decimal point. The monetary digits always remain strings.
  const point = integer.length + Number(exponent);
  const digits = integer + fraction;
  const whole = (point <= 0 ? '0' : digits.slice(0, point).padEnd(point, '0')).replace(/^0+(?=\d)/, '');
  const tail = (point <= 0 ? '0'.repeat(-point) + digits : digits.slice(point)).padEnd(2, '0');
  const firstGroup = whole.length % 3 || 3;
  const groups = [whole.slice(0, firstGroup), ...(whole.slice(firstGroup).match(/.{3}/g) ?? [])];
  return `${sign}R$ ${groups.join('.')},${tail}`;
}

export function formatDate(date: string): string {
  const [year, month, day] = date.split('-');
  return `${day}/${month}/${year}`;
}

export function dateInZone(date: Date, timeZone: string): string {
  const parts = new Intl.DateTimeFormat('en', {
    timeZone, year: 'numeric', month: '2-digit', day: '2-digit',
  }).formatToParts(date);
  const part = (type: string) => parts.find(item => item.type === type)?.value;
  return `${part('year')}-${part('month')}-${part('day')}`;
}

export function countMissingDays(start: string, end: string, rows: Balance[]): number {
  const expected = Math.round((Date.parse(end) - Date.parse(start)) / 86_400_000) + 1;
  const present = new Set(rows.filter(row => row.date >= start && row.date <= end).map(row => row.date));
  return Math.max(0, expected - present.size);
}

export function readIdentity(jwt: string): { subject: string; profile: Profile } {
  const segment = jwt.split('.')[1];
  if (!segment) throw new Error('Invalid session token');
  const claims: unknown = JSON.parse(atob(segment.replace(/-/g, '+').replace(/_/g, '/')));
  const { sub: subject, profile } = record(claims);
  if (typeof subject !== 'string' || !subject ||
      (profile !== 'FUNCIONARIO' && profile !== 'CONTADOR' && profile !== 'GESTOR')) {
    throw new Error('Invalid session profile');
  }
  return { subject, profile };
}

export class EntryAttempts {
  private readonly keys = new Map<string, string>();

  keyFor(subject: string, body: string, generate = () => crypto.randomUUID()): string {
    const identity = JSON.stringify([subject, body]);
    const key = this.keys.get(identity) ?? generate();
    this.keys.set(identity, key);
    return key;
  }

  complete(subject: string, body: string): void {
    this.keys.delete(JSON.stringify([subject, body]));
  }
}
