[Accueil](../../README.md) / [Rapport](../README.md) / [Schémas](../schemas/README.md)

# Architecture et flux

![Vue des services et protocoles](architecture.png)

[Source SVG](architecture.svg) · [Ports et responsabilités](../README.md) · [Contrats REST](../api.md)

## Cycle de vie d’une demande

```mermaid
stateDiagram-v2
    [*] --> EN_ATTENTE : Dépôt confirmé
    EN_ATTENTE --> ACCEPTEE : Acceptation motivée
    EN_ATTENTE --> REFUSEE : Refus motivé
    ACCEPTEE --> [*]
    REFUSEE --> [*]
```

Un brouillon annulé ne reçoit aucune référence. Une nouvelle décision sur un état final déclenche HTTP 409.

## Association et dépôt Telegram

```mermaid
sequenceDiagram
    actor U as Client
    participant A as Angular
    participant B as Bot
    participant C as Crédit
    U->>A: Obtenir un code
    A->>C: POST /telegram-link/code via gateway
    C-->>A: Code et expiration
    A-->>U: Afficher le code
    U->>B: /start CODE
    B->>C: linkTelegramAccount(userId, code)
    C-->>B: Nom du client associé
    U->>B: /credit
    B->>C: getLinkedCustomer(userId)
    C-->>B: Identité associée
    U->>B: Montant et durée
    B-->>U: Récapitulatif
    alt Confirmation
        U->>B: Confirmer
        B->>C: submitCreditRequest(userId, montant, durée, confirmationId)
        C-->>B: Référence et statut
        B-->>U: Référence
    else Annulation
        U->>B: /annuler
        B-->>U: Brouillon abandonné
    end
```

## Décision et diffusion

```mermaid
sequenceDiagram
    actor A as Conseiller
    participant C as Crédit via gateway
    participant D as credit_db
    participant P as OutboxPublisher
    participant K as Kafka
    participant J as Audit
    participant N as Notifications
    A->>C: PUT décision et motif
    C->>D: Verrouiller le dossier
    alt Dossier en attente
        C->>D: Valider décision et événement ensemble
        C-->>A: Dossier traité
        P->>D: Lire les lignes en attente
        P->>K: Publier avec la référence en clé
        K-->>P: Accusé de réception
        P->>D: Renseigner publishedAt
        par Groupe audit-service
            K-->>J: Enregistrer la décision
        and Groupe notification-service
            K-->>N: Créer le message client
        end
    else Dossier déjà traité
        C-->>A: HTTP 409
    end
```

Le diagramme montre un ordre possible après validation de la transaction. Le client HTTP peut recevoir la réponse avant ou après la publication. Le [mécanisme de reprise](../features/kafka.md) couvre les interruptions.
