[Accueil](../README.md) / [Rapport](README.md) / [Installation locale](installation.md)

# Déploiement de démonstration

[Angular sur Vercel](https://e-bank.phisitronics.tech) · [Bot Telegram](https://t.me/EBank_SDIA_2026_bot)

Le backend est démarré pour les démonstrations. Un front accessible peut donc afficher une erreur de connexion lorsque le backend est arrêté.

## Chemin d’une requête

```mermaid
flowchart LR
    Web[Navigateur] --> V[Vercel]
    V -->|API| G[Gateway 9080]
    Web -->|Connexion OIDC| G
    subgraph ACA[Azure Container Apps]
        G --> S[Services Java]
        G --> KC[Keycloak]
        S --> K[Kafka]
    end
    S --> DB[(PostgreSQL externe)]
    KC --> DB
```

Le [build Vercel](../front-end/vercel.json) copie [config.vercel.json](../front-end/config.vercel.json) vers `public/config.json` avant de construire Angular. Le même fichier Vercel réécrit les requêtes `/api` vers la gateway. En cas de changement de domaine Azure, aligner ces deux fichiers, `connect-src` dans la politique CSP et l’origine du front autorisée par Keycloak. Vercel ajoute aussi HSTS, `nosniff` et l’interdiction d’afficher le site dans un cadre.

## Images et environnement

Trois workflows GitHub Actions couvrent la chaîne.

| Workflow | Déclenchement | Rôle |
| --- | --- | --- |
| [ci](../.github/workflows/ci.yml) | Pull request et `main` | Tests Maven et build Angular |
| [deploy](../.github/workflows/deploy.yml) | `main`, si le backend change | Publie les images `backend`, `keycloak` et `postgres` sur GHCR, puis met à jour l’application Azure `ebank` et vérifie qu’elle répond |
| [backend](../.github/workflows/backend.yml) | Manuel | `start` avant une démonstration, `stop` après |

L’image `postgres` ne sert plus à la nouvelle configuration. Elle pourra être retirée après le passage à la base externe. Vercel construit et publie le front à chaque push sur `main`. GitHub se connecte à Azure avec un jeton temporaire (OIDC). Trois variables du dépôt désignent l’identité : `AZURE_CLIENT_ID`, `AZURE_TENANT_ID` et `AZURE_SUBSCRIPTION_ID`. Le jeton Telegram et les autres secrets restent dans l’application Azure.

```bash
gh workflow run backend -f action=start
gh workflow run backend -f action=stop
```

Les trois conteneurs partagent le réseau d’une réplique. L’entrée HTTPS cible la gateway sur 9080 qui relaie le realm et les ressources Keycloak. La console d’administration, MCP et `/internal` ne figurent pas dans les routes publiques.

## Base de données et secrets

PostgreSQL est externe et persistant : `customer_db`, `account_db`, `credit_db`, `notification_db`, `audit_db` et `keycloak_db`. Créer les bases une fois avec un compte autorisé.

```bash
psql "host=SERVEUR user=UTILISATEUR dbname=postgres sslmode=require" -f docker/postgres/init.sql
```

Les conteneurs refusent de démarrer si une adresse de base ou un secret manque, car les valeurs de développement sont publiques. Les comptes de démonstration prennent le mot de passe `EBANK_DEMO_PASSWORD`, de 12 caractères au moins.

| Secret | Utilisé par |
| --- | --- |
| `DB_PASSWORD` | Services et Keycloak |
| `TELEGRAM_BOT_CLIENT_SECRET`, `CUSTOMER_SERVICE_CLIENT_SECRET` | Keycloak et le service concerné |
| `SIGNUP_OTP_SECRET` | Empreinte des codes d’inscription |
| `EBANK_DEMO_PASSWORD`, `KC_BOOTSTRAP_ADMIN_PASSWORD` | Premier démarrage de Keycloak |

Ces valeurs entrent dans la base au premier démarrage. Les garder identiques d’un déploiement à l’autre.

## Changer le realm en ligne

`--import-realm` ne modifie pas un realm existant. Appliquer le changement dans le conteneur, puis le reporter dans le [fichier du realm](../keycloak/ebank-realm-realm.json).

```bash
az containerapp exec -g badhacker -n ebank --container keycloak --command bash
```

Dans ce terminal, `kcadm.sh` demande le mot de passe d’administration.

```bash
/opt/keycloak/bin/kcadm.sh config credentials --server http://localhost:8190 --realm master --user admin
```

```bash
/opt/keycloak/bin/kcadm.sh update realms/ebank-realm -s accessTokenLifespan=600
```

Un nouveau secret de client se change des deux côtés : dans Keycloak avec `kcadm.sh`, puis dans Azure.

## Contrôles après démarrage

1. Charger le front, choisir **Se connecter** et vérifier la page du realm `ebank-realm`.
2. Déposer une demande de démonstration et vérifier sa visibilité dans la session conseiller.
3. Contrôler le retour de la décision, la notification et le journal par référence.

L’environnement utilise 4 vCPU et 8 Gio. Il est prévu pour des sessions temporaires. Les données restent dans la base externe. Seuls les événements Kafka sont perdus au redémarrage. Arrêter l’application après la séance et vérifier son état dans Azure.
