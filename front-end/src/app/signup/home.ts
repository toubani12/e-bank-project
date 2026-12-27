import { Component } from '@angular/core';
import { auth } from '../core/auth';

/** Accueil des visiteurs qui ne sont pas connectes. */
@Component({
  selector: 'app-home',
  template: `
    <section>
      <h1>Votre demande de crédit, suivie de bout en bout</h1>
      <p>Déposez-la ici ou sur Telegram. Un conseiller l’étudie et vous recevez sa décision motivée.</p>
      <div>
        <button class="btn primary" (click)="auth.login()">Se connecter</button>
        <a class="btn" href="/inscription">Ouvrir un compte</a>
      </div>
    </section>
  `,
  styles: `
    section { max-width: 620px; padding: 56px 0; }
    p { margin: 14px 0 28px; font-size: 17px; color: var(--muted); }
    div { display: flex; flex-wrap: wrap; gap: 12px; }
    a { color: inherit; text-decoration: none; }
  `,
})
export class Home {
  auth = auth;
}
