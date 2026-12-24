import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { EbankApi } from '../core/api';
import { auth } from '../core/auth';
import { DossierTrack } from '../core/dossier-track';
import { Flash, errorText } from '../core/error';
import { BankAccount, CreditRequest, LinkCode, LinkStatus, Notification, STATUS_LABEL } from '../core/models';

type Tab = 'credits' | 'notifications' | 'telegram';

@Component({
  selector: 'app-client-space',
  imports: [FormsModule, DatePipe, DecimalPipe, DossierTrack],
  templateUrl: './client-space.html',
  styleUrl: './client-space.css',
})
export class ClientSpace {
  private api = inject(EbankApi);
  STATUS_LABEL = STATUS_LABEL;
  firstName = auth.firstName;
  amounts = [20000, 50000, 80000, 150000];

  tab = signal<Tab>('credits');
  accounts = signal<BankAccount[]>([]);
  requests = signal<CreditRequest[]>([]);
  notifications = signal<Notification[]>([]);
  link = signal<LinkStatus | null>(null);
  linkCode = signal<LinkCode | null>(null);
  flash = signal<Flash>(null);
  step = signal<'form' | 'review' | 'done'>('form');
  sent = signal<CreditRequest | null>(null);
  sending = signal(false);
  copied = signal(false);
  seen = signal(readSeen());
  unread = computed(() => this.notifications().filter((n) => n.createdAt > this.seen()).length);

  amount: number | null = 50000;
  duration: number | null = 24;

  constructor() {
    this.refresh();
    const timer = setInterval(() => this.refresh(), 5000);
    inject(DestroyRef).onDestroy(() => clearInterval(timer));
  }

  show(tab: Tab) {
    this.tab.set(tab);
    this.flash.set(null);
    if (tab === 'notifications') this.markSeen();
  }

  refresh() {
    if (!this.accounts().length) this.api.accounts().subscribe({ next: (v) => this.accounts.set(v), error: () => {} });
    this.api.myRequests().subscribe({ next: (v) => this.requests.set(v), error: (e) => this.fail(e) });
    this.api.notifications().subscribe({
      next: (v) => { this.notifications.set(v); if (this.tab() === 'notifications') this.markSeen(); }, error: () => {},
    });
    this.api.linkStatus().subscribe({
      next: (v) => { this.link.set(v); if (v.linked) this.linkCode.set(null); }, error: () => {},
    });
  }

  confirm() {
    this.sending.set(true);
    this.api.submit(this.amount!, this.duration!).subscribe({
      next: (r) => { this.sent.set(r); this.sending.set(false); this.step.set('done'); this.refresh(); },
      error: (e) => { this.fail(e); this.sending.set(false); this.step.set('form'); },
    });
  }

  newCode() { this.api.newLinkCode().subscribe({ next: (c) => this.linkCode.set(c), error: (e) => this.fail(e) }); }

  unlink() { this.api.unlink().subscribe({ next: () => this.refresh(), error: (e) => this.fail(e) }); }

  copy(text: string) {
    navigator.clipboard.writeText(text).then(() => {
      this.copied.set(true);
      setTimeout(() => this.copied.set(false), 2000);
    }, () => {});
  }

  private markSeen() {
    const last = this.notifications()[0]?.createdAt;
    if (!last) return;
    this.seen.set(last);
    try { localStorage.setItem(SEEN_KEY, last); } catch { /* stockage indisponible */ }
  }

  private fail(e: any) { this.flash.set({ ok: false, text: errorText(e) }); }
}

const SEEN_KEY = 'ebank-notifications-lues';
function readSeen(): string {
  try { return localStorage.getItem(SEEN_KEY) ?? ''; } catch { return ''; }
}
