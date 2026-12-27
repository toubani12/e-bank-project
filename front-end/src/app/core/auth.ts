import Keycloak from 'keycloak-js';
import { HttpInterceptorFn } from '@angular/common/http';
import { from, switchMap } from 'rxjs';

let keycloak: Keycloak | undefined;

/** Connexion OpenID Connect (code + PKCE). Les droits sont verifies par les services, pas par cet affichage. */
export const auth = {
  get connected(): boolean { return !!keycloak?.authenticated; },
  get name(): string { return keycloak?.tokenParsed?.['name'] ?? ''; },
  get firstName(): string { return keycloak?.tokenParsed?.['given_name'] ?? ''; },
  hasRole(role: string): boolean { return !!keycloak?.hasRealmRole(role); },
  login() { keycloak?.login(); },
  logout() { keycloak?.logout({ redirectUri: location.origin + '/' }); },
};

/** Reprend une session ouverte. Sans session, l'accueil public s'affiche. */
export async function initAuth(): Promise<void> {
  const cfg = await fetch('/config.json').then((r) => r.json());
  keycloak = new Keycloak({ url: cfg.keycloakUrl, realm: cfg.realm, clientId: cfg.clientId });
  await keycloak.init({ onLoad: 'check-sso', pkceMethod: 'S256', checkLoginIframe: false });
}

/** Renouvelle le jeton s'il expire dans moins de 30 s, puis l'ajoute aux appels de l'API. */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const kc = keycloak;
  if (!kc || !req.url.startsWith('/api')) return next(req);
  const token = kc.updateToken(30).then(() => kc.token, () => { kc.login(); return undefined; });
  return from(token).pipe(switchMap((t) => next(req.clone({ setHeaders: { Authorization: `Bearer ${t}` } }))));
};
