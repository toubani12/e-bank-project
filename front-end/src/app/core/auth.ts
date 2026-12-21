import Keycloak from 'keycloak-js';
import { HttpInterceptorFn } from '@angular/common/http';
import { from, switchMap } from 'rxjs';

let keycloak: Keycloak;

/** Connexion OpenID Connect (code + PKCE). Les droits sont verifies par les services, pas par cet affichage. */
export const auth = {
  get name(): string { return keycloak.tokenParsed?.['name'] ?? ''; },
  get firstName(): string { return keycloak.tokenParsed?.['given_name'] ?? ''; },
  hasRole(role: string): boolean { return keycloak.hasRealmRole(role); },
  logout() { keycloak.logout({ redirectUri: location.origin + '/' }); },
};

export async function initAuth(): Promise<void> {
  const cfg = await fetch('/config.json').then((r) => r.json());
  keycloak = new Keycloak({ url: cfg.keycloakUrl, realm: cfg.realm, clientId: cfg.clientId });
  await keycloak.init({ onLoad: 'login-required', pkceMethod: 'S256', checkLoginIframe: false });
}

/** Renouvelle le jeton s'il expire dans moins de 30 s, puis l'ajoute aux appels de l'API. */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  if (!req.url.startsWith('/api')) return next(req);
  const token = keycloak.updateToken(30).then(() => keycloak.token, () => { keycloak.login(); return undefined; });
  return from(token).pipe(switchMap((t) => next(req.clone({ setHeaders: { Authorization: `Bearer ${t}` } }))));
};
