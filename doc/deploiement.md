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

Le [workflow GitHub Actions](../.github/workflows/images.yml) construit les cibles `backend`, `keycloak` et `postgres` du [Dockerfile](../deploy/azure/Dockerfile) et les publie sur GHCR avec les tags du commit et `latest`. Kafka utilise sa propre image.

Le [script Azure](../deploy/azure/deploy.sh) cible par défaut le groupe `badhacker`, l’environnement existant `badhacker-std-env` et l’application `ebank`. Vérifier l’abonnement, puis adapter `RG`, `ENVIRONMENT`, `APP`, `FRONT_URL`, `IMAGES` et `TAG` au déploiement voulu. Pour reproduire une version, choisir un tag de commit publié.

Avec Bash, Azure CLI authentifiée et OpenSSL, exécuter seulement la commande correspondant à l’action souhaitée dans l’environnement autorisé.

| Action | Commande |
| --- | --- |
| Créer ou mettre à jour | `./deploy/azure/deploy.sh` |
| Arrêter après démonstration | `./deploy/azure/deploy.sh stop` |
| Redémarrer | `./deploy/azure/deploy.sh start` |

Le script demande le jeton Telegram. Laisser la saisie vide pour désactiver le bot. Les quatre conteneurs partagent le réseau d’une réplique. L’entrée HTTPS cible la gateway sur 9080 qui relaie le realm et les ressources Keycloak. La console d’administration et MCP ne figurent pas dans les routes publiques.

## Contrôles après démarrage

1. Charger le front et vérifier la redirection vers le realm `ebank-realm`.
2. Déposer une demande de démonstration et vérifier sa visibilité dans la session conseiller.
3. Contrôler le retour de la décision, la notification et le journal par référence.

L’environnement utilise 4 vCPU et 8 Gio selon le script. Il est prévu pour des sessions temporaires. Les données peuvent disparaître au redémarrage. Arrêter l’application après la séance et vérifier son état dans Azure.
