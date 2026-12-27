import { bootstrapApplication } from '@angular/platform-browser';
import { appConfig } from './app/app.config';
import { App } from './app/app';
import { initAuth } from './app/core/auth';

// l'inscription s'ouvre sans passer par Keycloak
(location.pathname === '/inscription' ? Promise.resolve() : initAuth())
  .then(() => bootstrapApplication(App, appConfig))
  .catch((err) => {
    console.error(err);
    document.body.textContent = 'Connexion à Keycloak impossible. Vérifiez que le conteneur est démarré.';
  });
