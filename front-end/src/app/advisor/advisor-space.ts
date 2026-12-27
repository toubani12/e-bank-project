import { Component, DestroyRef, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { EbankApi, Period } from '../core/api';
import { Flash, errorText } from '../core/error';
import { AuditEntry, CreditRequest, CreditStats, STATUS_LABEL } from '../core/models';

@Component({
  selector: 'app-advisor-space',
  imports: [FormsModule, DatePipe, DecimalPipe],
  templateUrl: './advisor-space.html',
  styleUrl: '../core/space.css',
})
export class AdvisorSpace {
  private api = inject(EbankApi);
  STATUS_LABEL = STATUS_LABEL;

  tab = signal<'dashboard' | 'audit'>('dashboard');
  stats = signal<CreditStats | null>(null);
  requests = signal<CreditRequest[]>([]);
  selected = signal<CreditRequest | null>(null);
  history = signal<AuditEntry[] | null>(null);
  flash = signal<Flash>(null);

  from = '';
  to = '';
  reason = '';
  auditReference = '';

  constructor() {
    this.refresh();
    const timer = setInterval(() => this.refresh(), 5000);
    inject(DestroyRef).onDestroy(() => clearInterval(timer));
  }

  show(tab: 'dashboard' | 'audit') {
    this.tab.set(tab);
    this.flash.set(null);
  }

  refresh() {
    const period = this.period();
    this.api.stats(period).subscribe({ next: (v) => this.stats.set(v), error: (e) => this.fail(e) });
    this.api.requests(period).subscribe({ next: (v) => this.requests.set(v), error: (e) => this.fail(e) });
  }

  clearPeriod() {
    this.from = this.to = '';
    this.refresh();
  }

  select(r: CreditRequest) {
    this.selected.set(r);
    this.reason = '';
    this.flash.set(null);
  }

  decide(accepted: boolean) {
    const reference = this.selected()!.reference;
    this.api.decide(reference, accepted, this.reason).subscribe({
      next: () => {
        this.flash.set({ ok: true, text: `Demande ${reference} ${accepted ? 'acceptée' : 'refusée'}` });
        this.selected.set(null);
        this.refresh();
      },
      error: (e) => { this.fail(e); this.refresh(); },
    });
  }

  openAudit(reference: string) {
    this.auditReference = reference;
    this.show('audit');
    this.searchAudit();
  }

  searchAudit() {
    this.api.audit(this.auditReference.trim()).subscribe({ next: (v) => this.history.set(v), error: (e) => this.fail(e) });
  }

  delay(seconds: number | null | undefined): string {
    if (seconds == null) return '-';
    const d = Math.floor(seconds / 86400), h = Math.floor((seconds % 86400) / 3600), m = Math.floor((seconds % 3600) / 60);
    if (d) return `${d} j ${h} h`;
    if (h) return `${h} h ${m} min`;
    return m ? `${m} min ${seconds % 60} s` : `${seconds} s`;
  }

  /** Journees completes dans le fuseau du navigateur, jour de fin inclus. */
  private period(): Period {
    const period: Period = {};
    if (this.from) period.from = new Date(this.from + 'T00:00').toISOString();
    if (this.to) {
      const end = new Date(this.to + 'T00:00');
      end.setDate(end.getDate() + 1);
      period.to = end.toISOString();
    }
    return period;
  }

  private fail(e: any) { this.flash.set({ ok: false, text: errorText(e) }); }
}
