# E-Bank : demandes de crédit

Suite du projet E-Bank (Pr. Mohamed YOUSSFI, Master SDIA, ENSET). Un client dépose une demande de crédit depuis Angular ou depuis un chatbot Telegram relié par MCP, un conseiller la traite, et Kafka diffuse les événements.

Extension choisie : **journal d'audit**.

## Architecture

![Architecture](docs/architecture.png)

Source : [docs/architecture.svg](docs/architecture.svg). Les services s'enregistrent dans Eureka. Les services métier et le bot lisent leur configuration dans `config-repo/` via `config-service`.

| Module | Port | Rôle |
|---|---|---|
| `discovery-service` | 9061 | Eureka |
| `config-service` | 9088 | Spring Cloud Config, dossier `config-repo/` |
| `gateway-service` | 9080 | Point d'entrée des API |
| `customer-service` | 9081 | Clients (H2) |
| `account-service` | 9082 | Comptes (H2), appelle `customer-service` avec OpenFeign |
| `credit-service` | 9083 | Demandes de crédit, association Telegram, serveur MCP, producteur Kafka |
| `notification-service` | 9084 | Consommateur des décisions, notifications du client |
| `audit-service` | 9085 | Consommateur indépendant, historique par référence |
| `telegram-bot-service` | 9086 | Chatbot, client MCP |
| `ebank-common` | | Rôles Keycloak, événement et topic Kafka partagés |
| `front-end` | 4200 | Angular 22 |

Infrastructure Docker : PostgreSQL (5434, une base par service), Kafka (9094), Keycloak (8190).

### Origine du code

- `customer`, `account`, `gateway`, `config` et `discovery` viennent de [bank-account-service](https://github.com/toubani12/bank-account-service), passés à Spring Boot 3.5 et Java 21. Les packages en double `net.youssfi` et Spring Data REST ont été retirés : Data REST publiait les tables sans contrôle de rôle.
- `config-repo/` reprend [bank-account-config](https://github.com/toubani12/bank-account-config), selon l'organisation de [sdia-billing-microservices](https://github.com/toubani12/sdia-billing-microservices) (Maven multi-module, configuration dans le dépôt).

## Lancement

Prérequis : Docker, Java 21 ou plus, Maven, Node 22 ou plus.

1. Configurer le chatbot :
   ```bash
   cp .env.example .env
   ```
   Dans Telegram, ouvrir **@BotFather**, envoyer `/newbot`, puis reporter le jeton et le nom du bot dans `.env`. Sans jeton, utiliser le [simulateur](#tester-sans-compte-telegram).

2. Lancer l'infrastructure et les services, avec IntelliJ IDEA :
   ```bash
   docker compose up -d --wait
   ```
   Ouvrir le dossier `e-bank` (le `pom.xml` racine charge les modules), puis lancer la configuration **E-Bank (tous les services)**. L'ordre de démarrage est libre.

   Ou en ligne de commande :
   ```bash
   mvn package
   ./scripts/start.sh
   ```

3. Lancer le front :
   ```bash
   cd front-end && npm ci && npm start
   ```
   Puis ouvrir http://localhost:4200.

Arrêt : `./scripts/stop.sh`. Remise à zéro des données : `docker compose down -v`.

## Déploiement en ligne

Application : https://ebank-toubani.vercel.app (backend allumé pour les démonstrations). Chatbot : [@EBank_SDIA_2026_bot](https://t.me/EBank_SDIA_2026_bot).

Le front est sur Vercel, le backend dans l'environnement Azure Container Apps déjà utilisé par badhacker.

| Élément | Où |
|---|---|
| Front Angular | Vercel, dossier `front-end` ; `vercel.json` envoie `/api` vers la gateway |
| Neuf services, Keycloak, Kafka, PostgreSQL | Une Container App `ebank`, quatre conteneurs qui communiquent par `localhost` |
| Images | GHCR, publiées par `.github/workflows/images.yml` |

```bash
./deploy/azure/deploy.sh         # créer ou mettre à jour
./deploy/azure/deploy.sh stop    # arrêter après la démonstration
./deploy/azure/deploy.sh start   # relancer
```

- Seule la gateway est publique. La connexion Keycloak passe par elle, pas sa console d'administration.
- L'application utilise 4 vCPU et 8 Gio : le quota gratuit mensuel couvre environ 12 heures. L'arrêter après usage.
- Les données sont remises à zéro à chaque démarrage.

## Comptes de démonstration

| Compte | Mot de passe | Rôle |
|---|---|---|
| `client1` (Hassan Elhoumi) | `1234` | CLIENT |
| `client2` (Mohamed Elhannaoui) | `1234` | CLIENT |
| `conseiller1` (Salma Bennani) | `1234` | CONSEILLER |

Console Keycloak : http://localhost:8190, `admin` / `admin`. Ces identifiants, et le secret du client `telegram-bot`, ne servent qu'en local.

## Kafka

| | |
|---|---|
| Topic | `credit-events`, 3 partitions, déclaré par les services |
| Clé | référence de la demande, donc dépôt et décision restent dans l'ordre |
| Événements | `CREDIT_REQUEST_CREATED`, `CREDIT_REQUEST_DECIDED` |
| Groupes | `notification-service`, `audit-service` |

- **Publication après l'enregistrement.** La demande et l'événement sont écrits dans la même transaction (table `outbox_event`), puis `OutboxPublisher` envoie l'événement. Si Kafka est arrêté, il part au retour du broker.
- **Pas de doublon.** L'`eventId` est la clé primaire des tables `notification` et `audit_entry`.

Lire le topic :
```bash
docker compose exec kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 \
  --topic credit-events --from-beginning --property print.key=true
```

## Sécurité

Chaque service vérifie le JWT Keycloak et contrôle les rôles avec `@PreAuthorize`.

| API (via la gateway) | Rôle |
|---|---|
| `POST /credit-requests`, `GET /credit-requests/mine` | CLIENT |
| `GET /credit-requests/{reference}` | CLIENT (les siennes, sinon 403) ou CONSEILLER |
| `GET /credit-requests`, `GET /credit-requests/stats` (`from`, `to`) | CONSEILLER |
| `PUT /credit-requests/{reference}/decision` | CONSEILLER |
| `/telegram-link/**`, `GET /notifications`, `GET /accounts/me` | CLIENT |
| `GET /audit/{reference}` | CONSEILLER |

**Identité dans Telegram.** Angular, avec le client connecté, génère un code à usage unique valable 10 minutes. Le client l'envoie au bot, et `credit-service` associe l'identifiant Telegram au compte Keycloak. Ensuite, le bot transmet seulement l'identifiant Telegram : `credit-service` retrouve lui-même le client.

**Outils MCP** (`linkTelegramAccount`, `getLinkedCustomer`, `submitCreditRequest`) : `/mcp` n'accepte que le rôle `TELEGRAM_BOT` et n'est pas exposé par la gateway.

**Confirmation.** Le dialogue du bot suit des étapes fixes, sans modèle de langage : l'outil de dépôt n'est appelé qu'après le bouton Confirmer. Le brouillon reste en mémoire, donc un échange interrompu ne crée rien.

## Scénarios à tester

### Tester sans compte Telegram

`tools/telegram-simulator` imite l'API de Telegram en local. Le bot, MCP et `credit-service` restent les vrais. Dans `.env` :
```
TELEGRAM_API_URL=http://localhost:9097
TELEGRAM_BOT_TOKEN=simulateur
```
```bash
node tools/telegram-simulator/server.mjs   # chat sur http://localhost:9097
```
Relancer ensuite `telegram-bot-service`.

### Vérification automatique

```bash
mvn test                      # tests unitaires
node scripts/scenarios.mjs    # scénarios du sujet, avec le simulateur et les services lancés par start.sh
```

### Démonstration manuelle

1. `client1` : saisir 80 000 DH sur 36 mois, **Continuer**, **Confirmer le dépôt**, noter la référence.
2. Onglet **Telegram**, **Obtenir un code**, envoyer `/start CODE` au bot.
3. Dans le bot : `/credit`, `30000`, `12`, puis `/annuler`. Aucune demande n'apparaît dans Angular.
4. Dans le bot : `/credit`, `50000`, `24`, **Confirmer**. La référence arrive dans le chat et la demande apparaît dans Angular.
5. Arrêter les notifications : `./scripts/stop.sh notification-service` (ou le bouton Stop d'IntelliJ).
6. `conseiller1` (autre navigateur) : les deux demandes sont visibles. Traiter celle de Telegram, vérifier les compteurs et le délai moyen.
7. `client1` : le statut est à jour, sans notification. Relancer `./scripts/start.sh notification-service` : la notification arrive.
8. Rejouer l'événement de décision : l'étape 8 de `scripts/scenarios.mjs` le fait avec les outils de Kafka. Toujours une seule notification.
9. `conseiller1` : cliquer sur la référence pour ouvrir le **journal d'audit**.

## Captures

Prises sur l'application lancée en local. Le chat est celui du simulateur.

| | |
|---|---|
| Connexion Keycloak ![Connexion](docs/captures/01-connexion.png) | Confirmation dans Angular ![Confirmation](docs/captures/02-confirmation-angular.png) |
| Référence du dépôt Angular ![Dépôt](docs/captures/03-depot-angular.png) | Code d'association Telegram ![Code](docs/captures/04-code-telegram.png) |
| Dépôt depuis le chatbot ![Chatbot](docs/captures/05-chatbot.png) | Les deux demandes du client ![Espace client](docs/captures/06-espace-client.png) |
| Décision du conseiller ![Décision](docs/captures/07-decision.png) | Tableau de bord ![Tableau de bord](docs/captures/08-tableau-de-bord.png) |
| Notification ![Notification](docs/captures/09-notification.png) | Journal d'audit ![Audit](docs/captures/10-audit.png) |
