import { Component, computed, OnDestroy, signal } from '@angular/core';
import {
  type Balance, type Nature, type Profile, EntryAttempts, countMissingDays, dateInZone,
  entryBody, formatDate, formatMoney, readBalances, readEntryValue, readIdentity,
} from './cash-flow';

type View = 'entries' | 'reports';
type Message = { kind: 'success' | 'error' | 'warning'; text: string };
type Session = { token: string; profile: Profile; subject: string; requests: AbortController };
type Report = { rows: Balance[]; missing: number; period: boolean };

const profiles: Record<Profile, string> = {
  FUNCIONARIO: 'Funcionário', CONTADOR: 'Contador', GESTOR: 'Gestor',
};

class HttpFailure extends Error {
  constructor(readonly status: number) {
    super(`HTTP ${status}`);
  }
}

@Component({
  selector: 'app-root',
  templateUrl: './app.component.html',
  styleUrl: './app.component.css',
})
export class AppComponent implements OnDestroy {
  private readonly session = signal<Session | null>(null);
  private readonly attempts = new EntryAttempts();
  private expiryTimer?: ReturnType<typeof setTimeout>;

  readonly profile = computed(() => {
    const session = this.session();
    return session ? profiles[session.profile] : null;
  });
  readonly canPost = computed(() => {
    const profile = this.session()?.profile;
    return profile === 'FUNCIONARIO' || profile === 'CONTADOR';
  });
  readonly canReport = computed(() => {
    const profile = this.session()?.profile;
    return profile === 'CONTADOR' || profile === 'GESTOR';
  });
  readonly view = signal<View>('entries');
  readonly loginBusy = signal(false);
  readonly posting = signal(false);
  readonly reporting = signal(false);
  readonly loginMessage = signal<Message | null>(null);
  readonly entryMessage = signal<Message | null>(null);
  readonly reportMessage = signal<Message | null>(null);
  readonly report = signal<Report | null>(null);
  readonly entryDate = signal('');
  readonly periodStart = signal('');
  readonly periodEnd = signal('');
  readonly money = formatMoney;
  readonly dateLabel = formatDate;

  select(view: View): void {
    this.view.set(view);
  }

  async login(event: SubmitEvent, login: HTMLInputElement, password: HTMLInputElement): Promise<void> {
    event.preventDefault();
    if (this.loginBusy()) return;
    this.loginBusy.set(true);
    this.loginMessage.set(null);
    const credentials = JSON.stringify({ login: login.value.trim(), password: password.value });
    password.value = '';
    try {
      const response = await this.request('/api/v1/user/login', { method: 'POST',
        headers: { 'Content-Type': 'application/json' }, body: credentials });
      const { accessToken, expiresIn } = await response.json();
      if (typeof accessToken !== 'string' || typeof expiresIn !== 'number' ||
          !Number.isFinite(expiresIn) || expiresIn <= 0) throw new Error('Invalid session');
      const session: Session = { token: accessToken, ...readIdentity(accessToken), requests: new AbortController() };
      this.session.set(session);
      this.view.set(this.canPost() ? 'entries' : 'reports');
      this.expiryTimer = setTimeout(() => this.logout(true), Math.min(expiresIn, 900) * 1000);
      void this.loadFinancialDate(session);
    } catch (error) {
      this.loginMessage.set(this.failure(error, 'login'));
      password.focus();
    } finally {
      this.loginBusy.set(false);
    }
  }

  logout(expired = false): void {
    this.session()?.requests.abort();
    this.session.set(null);
    clearTimeout(this.expiryTimer);
    this.posting.set(false);
    this.reporting.set(false);
    this.entryMessage.set(null);
    this.reportMessage.set(null);
    this.report.set(null);
    this.loginMessage.set({ kind: expired ? 'warning' : 'success',
      text: expired ? 'Sua sessão expirou. Entre novamente para continuar.' : 'Sessão encerrada.' });
  }

  ngOnDestroy(): void {
    this.session()?.requests.abort();
    clearTimeout(this.expiryTimer);
  }

  async postEntry(event: SubmitEvent, date: HTMLInputElement, nature: HTMLSelectElement,
      amount: HTMLInputElement, description: HTMLTextAreaElement): Promise<void> {
    event.preventDefault();
    const session = this.session();
    if (!session || !this.canPost() || this.posting()) return;
    this.entryMessage.set(null);
    if (!date.value || !description.value.trim()) {
      this.entryMessage.set({ kind: 'error', text: 'Preencha a data e a descrição do lançamento.' });
      return;
    }

    let body: string;
    try {
      body = entryBody(date.value, nature.value as Nature, amount.value, description.value);
    } catch (error) {
      this.entryMessage.set({ kind: 'error', text: error instanceof Error ? error.message : 'Valor inválido.' });
      return;
    }

    this.posting.set(true);
    const key = this.attempts.keyFor(session.subject, body);
    try {
      const response = await this.request('/api/v1/financial-entry', {
        method: 'POST', headers: { 'Content-Type': 'application/json', 'Idempotency-Key': key }, body,
      }, session);
      const value = formatMoney(readEntryValue(await response.text()));
      if (!this.isCurrent(session)) return;
      this.attempts.complete(session.subject, body);
      this.entryMessage.set({ kind: 'success', text: `Lançamento de ${value} registrado com sucesso.` });
      amount.value = '';
      description.value = '';
    } catch (error) {
      if (this.isCurrent(session)) this.entryMessage.set(this.failure(error, 'entry'));
    } finally {
      if (this.isCurrent(session)) this.posting.set(false);
    }
  }

  async loadReport(event?: SubmitEvent, start?: string, end?: string): Promise<void> {
    event?.preventDefault();
    const session = this.session();
    if (!session || !this.canReport() || this.reporting()) return;
    const period = event !== undefined;
    this.report.set(null);
    this.reportMessage.set(null);
    if (period && (!start || !end || start > end)) {
      this.reportMessage.set({ kind: 'error', text: 'Informe um período válido. A data inicial deve vir primeiro.' });
      return;
    }
    this.reporting.set(true);
    const url = '/api/v1/financial-balance/report/' + (period
      ? 'period?' + new URLSearchParams({ startDate: start!, endDate: end! }) : 'd1');
    try {
      const response = await this.request(url, {}, session);
      const rows = response.status === 204 ? [] : readBalances(await response.text(), period);
      if (!this.isCurrent(session)) return;
      const missing = period ? countMissingDays(start!, end!, rows) : 0;
      this.report.set({ rows, missing, period });
      if (period && missing > 0) {
        this.reportMessage.set({ kind: 'warning', text: missing === 1
          ? '1 dia do período ainda não tem consolidado disponível.'
          : `${missing} dias do período ainda não têm consolidado disponível.` });
      } else {
        this.reportMessage.set({ kind: 'success', text: period ? 'Período completo.' : 'Consolidado D-1 disponível.' });
      }
    } catch (error) {
      if (this.isCurrent(session)) this.reportMessage.set(this.failure(error, 'report'));
    } finally {
      if (this.isCurrent(session)) this.reporting.set(false);
    }
  }

  private async loadFinancialDate(session: Session): Promise<void> {
    try {
      const response = await this.request('/financial-calendar.json', { signal: session.requests.signal });
      const { timeZone } = await response.json();
      const today = dateInZone(new Date(), timeZone);
      if (this.isCurrent(session)) {
        if (!this.entryDate()) this.entryDate.set(today);
        if (!this.periodStart()) this.periodStart.set(today.slice(0, 8) + '01');
        if (!this.periodEnd()) this.periodEnd.set(today);
      }
    } catch {
      // Date inputs remain usable when defaults cannot be loaded.
    }
  }

  private isCurrent(session: Session): boolean {
    return this.session() === session;
  }

  private async request(url: string, options: RequestInit = {}, session?: Session): Promise<Response> {
    const headers = new Headers(options.headers);
    if (session) headers.set('Authorization', `Bearer ${session.token}`);
    const timeout = AbortSignal.timeout(15_000);
    const signal = session?.requests.signal ?? options.signal;
    const response = await fetch(url, { ...options, headers, cache: 'no-store',
      signal: signal ? AbortSignal.any([signal, timeout]) : timeout });
    if (!response.ok) {
      if (response.status === 401 && session && this.isCurrent(session)) this.logout(true);
      throw new HttpFailure(response.status);
    }
    return response;
  }

  private failure(error: unknown, context: 'login' | 'entry' | 'report'): Message {
    const status = error instanceof HttpFailure ? error.status : 0;
    if (status === 401 && context === 'login') return { kind: 'error', text: 'Usuário ou senha inválidos.' };
    if (status === 403) return { kind: 'error', text: 'Seu perfil não tem permissão para esta operação.' };
    if (status === 404 && context === 'report') {
      return { kind: 'warning', text: 'O consolidado D-1 ainda não está disponível.' };
    }
    if (status === 409) {
      return { kind: 'warning', text: 'O dia financeiro está encerrado ou o lançamento conflita com um envio anterior. Confira os dados.' };
    }
    if (status === 400) return { kind: 'error', text: 'Confira os dados informados e tente novamente.' };
    if (status === 0 || status >= 500 || status === 429) {
      return { kind: 'warning', text: context === 'entry'
        ? 'Não foi possível confirmar o lançamento. Tente novamente com os mesmos dados para evitar duplicidade.'
        : 'Serviço temporariamente indisponível. Tente novamente em instantes.' };
    }
    return { kind: 'error', text: 'Não foi possível concluir a operação.' };
  }
}
