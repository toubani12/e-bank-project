<div align="center">

# E-Bank · Demandes de crédit

Un client dépose sa demande dans **Angular** ou sur **Telegram**, un conseiller décide, le client est notifié.

[Application](https://e-bank.phisitronics.tech) · [Bot Telegram](https://t.me/EBank_SDIA_2026_bot) · [Vidéo](doc/video/demonstration.mp4) · [Rapport technique](doc/README.md)

[![Tableau de bord du conseiller](doc/screens/08-tableau-de-bord.png)](doc/video/demonstration.mp4)

**[▶ Voir la démonstration, 2 min 58](doc/video/demonstration.mp4)**

</div>

## Lancer

Docker, JDK 21, Maven et Node.js 24.15+ sont nécessaires.

```bash
mvn package && ./scripts/start.sh                # Kafka, Keycloak, PostgreSQL et les services
cd front-end && npm ci && npm start              # http://localhost:4200
```

Telegram, IntelliJ, diagnostic et arrêt : [guide d’installation](doc/installation.md).

## Comptes de démonstration

| Identifiant | Nom | Rôle |
| --- | --- | --- |
| `client1` | Badr Eddine Toubani | Client |
| `client2` | Mohamed Elyoussefi | Client |
| `conseiller1` | Salma Bennani | Conseiller |

Mot de passe en local : `1234`.

Nouveau client : [inscription par téléphone et code Telegram](doc/features/inscription.md).

## Kafka

| Réglage | Valeur |
| --- | --- |
| Adresse | `localhost:9094`, modifiable avec `KAFKA_SERVERS` |
| Topic | `credit-events`, 3 partitions, clé = référence de la demande |
| Événements | `CREDIT_REQUEST_CREATED`, `CREDIT_REQUEST_DECIDED` |
| Groupes | `notification-service`, `audit-service` |

Publication, reprise et doublons : [configuration Kafka](doc/features/kafka.md).

## Architecture

[![Parcours Angular et Telegram, Keycloak, appel MCP et échanges Kafka](doc/diagrams/architecture.png)](doc/diagrams/README.md)

Séquences détaillées : [diagrammes](doc/diagrams/README.md).

## Scénarios à tester

1. Déposer deux demandes avec le même client, dans Angular puis sur Telegram.
2. Annuler un dépôt Telegram avant la confirmation.
3. Vérifier qu’un autre client et un simple client reçoivent un 403.
4. Décider pendant l’arrêt des notifications, puis les redémarrer.
5. Rejouer le même événement sans créer de doublon.

Étapes, résultats attendus et minutage de la vidéo : [scénarios](doc/tests.md).

## Captures

| | |
| --- | --- |
| [![Espace client](doc/screens/06-espace-client.png)](doc/features/credit.md) | [![Chatbot Telegram](doc/screens/05-chatbot.png)](doc/features/bot.md) |
| [![Décision](doc/screens/07-decision.png)](doc/features/decision.md) | [![Journal d’audit](doc/screens/10-audit.png)](doc/features/audit.md) |

[Les douze captures](doc/screens/README.md)

## Documentation

[Rapport technique](doc/README.md) · [Fonctionnalités](doc/README.md#parcours-et-responsabilités) · [API](doc/api.md) · [Événements et données](doc/schemas/README.md) · [Déploiement](doc/deploiement.md)

Master SDIA, ENSET · Pr. Mohamed YOUSSFI · Extension : **journal d’audit**
