[Accueil](../README.md) / [Rapport](README.md) / [Installation locale](installation.md)

# Déploiement de démonstration

[Angular sur Vercel](https://ebank-toubani.vercel.app) · [Bot Telegram](https://t.me/EBank_SDIA_2026_bot)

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
        S --> DB[(PostgreSQL)]
        S --> K[Kafka]
    end
```

Le [build Vercel](../front-end/vercel.json) copie [config.vercel.json](../front-end/config.vercel.json) vers `public/config.json` avant de construire Angular. Le même fichier Vercel réécrit les requêtes `/api` vers la gateway. En cas de changement de domaine Azure, aligner ces deux fichiers et l’origine du front autorisée par Keycloak.

## Images et environnement

Trois workflows GitHub Actions couvrent la chaîne.

| Workflow | Déclenchement | Rôle |
| --- | --- | --- |
| [ci](../.github/workflows/ci.yml) | Pull request et `main` | Tests Maven et build Angular |
| [deploy](../.github/workflows/deploy.yml) | `main`, si le backend change | Publie les images `backend`, `keycloak` et `postgres` sur GHCR, puis met à jour l’application Azure `ebank` et vérifie qu’elle répond |
| [backend](../.github/workflows/backend.yml) | Manuel | `start` avant une démonstration, `stop` après |

Vercel construit et publie le front à chaque push sur `main`. GitHub se connecte à Azure avec un jeton temporaire (OIDC). Trois variables du dépôt désignent l’identité : `AZURE_CLIENT_ID`, `AZURE_TENANT_ID` et `AZURE_SUBSCRIPTION_ID`. Le jeton Telegram et les autres secrets restent dans l’application Azure.

```bash
gh workflow run backend -f action=start
gh workflow run backend -f action=stop
```

Les quatre conteneurs partagent le réseau d’une réplique. L’entrée HTTPS cible la gateway sur 9080 qui relaie le realm et les ressources Keycloak. La console d’administration et MCP ne figurent pas dans les routes publiques.

## Contrôles après démarrage

1. Charger le front et vérifier la redirection vers le realm `ebank-realm`.
2. Déposer une demande de démonstration et vérifier sa visibilité dans la session conseiller.
3. Contrôler le retour de la décision, la notification et le journal par référence.

L’environnement utilise 4 vCPU et 8 Gio. Il est prévu pour des sessions temporaires. Les données peuvent disparaître au redémarrage. Arrêter l’application après la séance et vérifier son état dans Azure.
