import { Component } from '@angular/core';
import { auth } from './core/auth';
import { ClientSpace } from './client/client-space';
import { AdvisorSpace } from './advisor/advisor-space';

@Component({
  selector: 'app-root',
  imports: [ClientSpace, AdvisorSpace],
  template: `
    <header>
      <strong>E-Bank</strong>
      <span>{{ auth.name }} ({{ advisor ? 'conseiller' : 'client' }})</span>
      <button (click)="auth.logout()">Déconnexion</button>
    </header>
    <main>
      @if (advisor) { <app-advisor-space /> } @else { <app-client-space /> }
    </main>
  `,
  styles: `
    header { display: flex; align-items: center; gap: 16px; padding: 14px 28px; background: var(--navy); color: #fff; }
    header strong { font-size: 18px; flex: 1; }
    header button { background: transparent; border: 1px solid rgba(255,255,255,.4); color: #fff; padding: 6px 12px; border-radius: 6px; }
    main { padding: 22px 28px; max-width: 1300px; margin: 0 auto; }
  `,
})
export class App {
  auth = auth;
  advisor = auth.hasRole('CONSEILLER');
}
