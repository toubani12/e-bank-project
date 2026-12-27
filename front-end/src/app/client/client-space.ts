import { Component, DestroyRef, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { EbankApi } from '../core/api';
import { Flash, errorText } from '../core/error';
import { BankAccount, CreditRequest, LinkCode, LinkStatus, Notification, STATUS_LABEL } from '../core/models';

@Component({
  selector: 'app-client-space',
  imports: [FormsModule, DatePipe, DecimalPipe],
  templateUrl: './client-space.html',
  styleUrl: '../core/space.css',
})
export class ClientSpace {
  private api = inject(EbankApi);
  STATUS_LABEL = STATUS_LABEL;

  tab = signal<'credits' | 'notifications' | 'telegram'>('credits');
  accounts = signal<BankAccount[]>([]);
  requests = signal<CreditRequest[]>([]);
  notifications = signal<Notification[]>([]);
  link = signal<LinkStatus | null>(null);
  linkCode = signal<LinkCode | null>(null);
  flash = signal<Flash>(null);
  reviewing = signal(false);
  sending = signal(false);

  amount: number | null = null;
  duration: number | null = null;

  constructor() {
    this.api.accounts().subscribe({ next: (v) => this.accounts.set(v), error: (e) => this.fail(e) });
    this.refresh();
    const timer = setInterval(() => this.refresh(), 5000);
    inject(DestroyRef).onDestroy(() => clearInterval(timer));
  }

  show(tab: 'credits' | 'notifications' | 'telegram') {
    this.tab.set(tab);
    this.flash.set(null);
  }

  refresh() {
    this.api.myRequests().subscribe({ next: (v) => this.requests.set(v), error: (e) => this.fail(e) });
    this.api.notifications().subscribe({ next: (v) => this.notifications.set(v), error: () => {} });
    this.api.linkStatus().subscribe({
      next: (v) => { this.link.set(v); if (v.linked) this.linkCode.set(null); }, error: () => {},
    });
  }

  review() {
    this.flash.set(null);
    this.reviewing.set(true);
  }

  confirm() {
    this.sending.set(true);
    this.api.submit(this.amount!, this.duration!).subscribe({
      next: (r) => {
        this.flash.set({ ok: true, text: `Demande enregistrée. Référence : ${r.reference}` });
        this.amount = this.duration = null;
        this.done();
      },
      error: (e) => { this.fail(e); this.done(); },
    });
  }

  newCode() { this.api.newLinkCode().subscribe({ next: (c) => this.linkCode.set(c), error: (e) => this.fail(e) }); }

  unlink() { this.api.unlink().subscribe({ next: () => this.refresh(), error: (e) => this.fail(e) }); }

  private done() {
    this.sending.set(false);
    this.reviewing.set(false);
    this.refresh();
  }

  private fail(e: any) { this.flash.set({ ok: false, text: errorText(e) }); }
}
