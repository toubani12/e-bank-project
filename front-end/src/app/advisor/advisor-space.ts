import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { EbankApi, Period } from '../core/api';
import { Flash, errorText } from '../core/error';
import { History } from '../core/history';
import { AuditEntry, CHANNEL_LABEL, CreditRequest, CreditStats, CreditStatus, STATUS_LABEL } from '../core/models';

type Tab = 'dashboard' | 'audit';

@Component({
  selector: 'app-advisor-space',
  imports: [FormsModule, DatePipe, DecimalPipe, History],
  templateUrl: './advisor-space.html',
  styleUrl: './advisor-space.css',
})
export class AdvisorSpace {
  private api = inject(EbankApi);
  STATUS_LABEL = STATUS_LABEL;
  CHANNEL_LABEL = CHANNEL_LABEL;
  periods = [{ label: 'Toutes les dates', days: 0 }, { label: 'Aujourd’hui', days: 1 }, { label: '7 jours', days: 7 }, { label: '30 jours', days: 30 }];
  reasons = ['Revenus réguliers, dossier complet', 'Endettement trop élevé', 'Pièces manquantes'];

  tab = signal<Tab>('dashboard');
  stats = signal<CreditStats | null>(null);
  requests = signal<CreditRequest[]>([]);
  status = signal<CreditStatus | null>(null);
  search = signal('');
  selected = signal<CreditRequest | null>(null);
  selectedHistory = signal<AuditEntry[]>([]);
  history = signal<AuditEntry[] | null>(null);
  flash = signal<Flash>(null);
  days = signal<number | null>(0);

  /** Les trois compteurs servent aussi de filtre. */
  segments = computed(() => {
    const s = this.stats();
    return [
      { status: 'EN_ATTENTE' as const, label: 'En attente', count: s?.pending ?? 0 },
      { status: 'ACCEPTEE' as const, label: 'Acceptées', count: s?.accepted ?? 0 },
      { status: 'REFUSEE' as const, label: 'Refusées', count: s?.refused ?? 0 },
    ];
  });
  visible = computed(() => {
    const q = this.search().trim().toLowerCase();
    return this.requests().filter((r) => (!this.status() || r.status === this.status())
      && (!q || r.reference.toLowerCase().includes(q) || r.clientName.toLowerCase().includes(q)));
  });

  from = '';
  to = '';
  reason = '';
  auditReference = '';

  constructor() {
    this.refresh();
    const timer = setInterval(() => this.refresh(), 5000);
    inject(DestroyRef).onDestroy(() => clearInterval(timer));
  }

  show(tab: Tab) {
    this.tab.set(tab);
    this.flash.set(null);
  }

  refresh() {
    const period = this.period();
    this.api.stats(period).subscribe({ next: (v) => this.stats.set(v), error: (e) => this.fail(e) });
    this.api.requests(period).subscribe({ next: (v) => this.requests.set(v), error: (e) => this.fail(e) });
  }

  setDays(days: number) {
    this.days.set(days);
    this.to = days ? isoDay(new Date()) : '';
    const start = new Date();
    start.setDate(start.getDate() - days + 1);
    this.from = days ? isoDay(start) : '';
    this.refresh();
  }

  customPeriod() {
    this.days.set(null);
    this.refresh();
  }

  toggle(status: CreditStatus) { this.status.update((s) => (s === status ? null : status)); }

  open(r: CreditRequest) {
    this.selected.set(r);
    this.selectedHistory.set([]);
    this.reason = '';
    this.flash.set(null);
    this.api.audit(r.reference).subscribe({ next: (v) => this.selectedHistory.set(v), error: () => {} });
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

  searchAudit() {
    this.api.audit(this.auditReference.trim()).subscribe({ next: (v) => this.history.set(v), error: (e) => this.fail(e) });
  }

  delay(seconds: number | null | undefined): string {
    if (seconds == null) return 'Aucune décision';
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

function isoDay(d: Date): string {
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}
