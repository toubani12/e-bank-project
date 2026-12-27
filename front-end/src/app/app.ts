import { Component } from '@angular/core';
import { auth } from './core/auth';
import { ClientSpace } from './client/client-space';
import { AdvisorSpace } from './advisor/advisor-space';
import { Home } from './signup/home';
import { Signup } from './signup/signup';

@Component({
  selector: 'app-root',
  imports: [ClientSpace, AdvisorSpace, Home, Signup],
  template: `
    <header>
      <div class="in">
        <img src="logo.svg" alt="" width="34" height="34">
        <strong>E-Bank</strong>
        @if (auth.connected) {
          <span class="who"><b>{{ auth.name }}</b><small>{{ advisor ? 'Conseiller' : 'Client' }}</small></span>
          <button (click)="auth.logout()">Déconnexion</button>
        }
      </div>
    </header>
    <main>
      @if (signup) { <app-signup /> }
      @else if (!auth.connected) { <app-home /> }
      @else if (advisor) { <app-advisor-space /> }
      @else { <app-client-space /> }
    </main>
  `,
  styles: `
    header { background: var(--majorelle); color: #fff; }
    .in { display: flex; align-items: center; gap: 12px; max-width: 1240px; margin: 0 auto; padding: 14px 28px; }
    img { border: 1px solid rgba(255,255,255,.55); border-radius: 8px; }
    strong { flex: 1; font: 650 21px var(--display); }
    .who { text-align: right; line-height: 1.25; }
    .who b, .who small { display: block; }
    .who small { opacity: .85; }
    button { margin-left: 8px; padding: 8px 14px; border: 1px solid rgba(255,255,255,.55); border-radius: 8px; background: none; color: #fff; font-weight: 600; }
    button:hover { background: rgba(255,255,255,.14); }
    main { max-width: 1240px; margin: 0 auto; padding: 14px 28px 64px; }
    @media (max-width: 600px) { .in, main { padding-left: 16px; padding-right: 16px; } .who { display: none; } }
  `,
})
export class App {
  auth = auth;
  signup = location.pathname === '/inscription';
  advisor = auth.hasRole('CONSEILLER');
}
