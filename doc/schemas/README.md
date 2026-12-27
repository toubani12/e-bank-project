[Accueil](../../README.md) / [Rapport](../README.md) / [Diagrammes](../diagrams/README.md)

# Modèle de données et contrat Kafka

## Relations logiques

Le schéma présente les colonnes utiles à la lecture d’un dossier. Les traits représentent des rapprochements par identifiant ou référence. Chaque service gère son stockage sans clé étrangère entre bases.

```mermaid
erDiagram
    CUSTOMER ||--o{ BANK_ACCOUNT : possede
    CREDIT_REQUEST ||--|{ OUTBOX_EVENT : produit
    CREDIT_REQUEST ||--o{ AUDIT_ENTRY : retrace
    CREDIT_REQUEST ||--o| NOTIFICATION : motive
    CUSTOMER {
        bigint id PK
        string username UK
        string phone UK
        string email
        boolean active
    }
    BANK_ACCOUNT {
        string accountId PK
        bigint customerId
        double balance
        string currency
        string type
    }
    CREDIT_REQUEST {
        bigint id PK
        string reference UK
        string clientId
        string channel
        decimal amount
        int durationMonths
        string status
        instant createdAt
        instant decidedAt
        bigint decisionDelaySeconds
        string decidedBy
        string reason
        string confirmationId UK
    }
    OUTBOX_EVENT {
        bigint id PK
        string reference
        string payload
        instant publishedAt
    }
    AUDIT_ENTRY {
        string eventId PK
        string reference
        string type
        string actor
        instant occurredAt
        instant recordedAt
    }
    NOTIFICATION {
        string eventId PK
        string clientId
        string reference
        string message
        instant createdAt
    }
```

**Identités.** `customerId` est l’identifiant numérique du profil client. `clientId` dans les demandes et les notifications est le sujet Keycloak. La correspondance entre un utilisateur connecté et sa fiche passe par le nom de connexion.

| Stockage | Entités et contraintes |
| --- | --- |
| `customer_db` | `Customer.username` et `Customer.phone` uniques. `Signup` : empreintes du `signupId`, du jeton et du code. `OtpSend` : envois de codes par numéro |
| `account_db` | `BankAccount.accountId` calculé à partir du client et du type : un compte par type |
| `credit_db` | Référence unique, montant de précision 12 et échelle 2, identifiant de confirmation Telegram facultatif et unique, JSON de l’outbox limité à 4 000 caractères |
| `credit_db` | `TelegramLinkCode` indexé par code avec `clientId` unique et `expiresAt`. `TelegramLink` indexé par `telegramUserId` avec `clientId` unique et `linkedAt` |
| `notification_db` | Une ligne par événement de décision consommé, message limité à 700 caractères |
| `audit_db` | Une ligne par événement consommé, index sur `reference`, motif limité à 500 caractères |

Les bases PostgreSQL sont définies dans [init.sql](../../docker/postgres/init.sql). La [configuration commune](../../config-repo/application.yml) utilise Hibernate `ddl-auto: update`. Les [entités du crédit](../../credit-service/src/main/java/badr/toubani/creditservice/entities) restent la référence pour les champs persistés.

## Événements de crédit

[Type Java](../../ebank-common/src/main/java/badr/toubani/common/events/CreditEvent.java) · [JSON Schema 2020-12](credit-event.schema.json) · [Exemple de dépôt](depot.json) · [Exemple de décision](decision.json)

Le schéma décrit la configuration par défaut et sert à vérifier les exemples. Les services échangent le JSON du record Java. Aucun registre de schémas n’est requis par le projet.

| Champ | Dépôt | Décision |
| --- | --- | --- |
| `reference` | Clé Kafka du dossier | Même clé |
| `eventId` | UUID généré pour le dépôt | Nouvel UUID, conservé lors d’un rejeu |
| `type` | `CREDIT_REQUEST_CREATED` | `CREDIT_REQUEST_DECIDED` |
| `status` | `EN_ATTENTE` | `ACCEPTEE` ou `REFUSEE` |
| `reason`, `decidedBy` | `null` | Motif et nom du conseiller |
| `occurredAt` | Instant du dépôt | Instant de la décision |

Dans les deux exemples, la demande de 80 000 DH sur 36 mois est acceptée après 240 secondes. Le canal reste `ANGULAR` et le client reste le même. La [notification](../features/notifications.md) est créée au second événement uniquement.
