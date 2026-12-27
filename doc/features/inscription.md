[E-Bank](../../README.md) / [Rapport](../README.md) / [API](../api.md)

# Inscription par téléphone

## Ouvrir un compte

Ouvrir `/inscription`, saisir prénom, nom et numéro, puis suivre le lien vers le bot. Appuyer sur **Partager mon numéro**, recopier le code reçu et choisir un mot de passe d’au moins 10 caractères. La connexion se fait ensuite avec le numéro au format international. `/credit` fonctionne aussitôt dans Telegram.

## Séquence

```mermaid
sequenceDiagram
    actor U as Client
    participant A as Angular
    participant S as customer-service
    participant B as Bot
    participant K as Keycloak
    participant X as Comptes et crédit
    U->>A: Prénom, nom, téléphone
    A->>S: POST /signup
    S->>S: Numéro E.164, empreintes du signupId et du jeton
    S-->>A: signupId et lien t.me, même réponse si le compte existe
    U->>B: /start signup_JETON
    B->>S: /internal/signup/open (JWT de service)
    S->>S: Jeton consommé et lié à ce compte Telegram
    B-->>U: Bouton Partager mon numéro
    U->>B: Contact
    B->>S: /internal/signup/contact
    alt Contact d’un tiers, autre numéro ou compte existant
        S-->>B: Refus motivé, aucun code
        B-->>U: Message dans la conversation privée
    else Numéro vérifié
        S->>S: Code aléatoire, HMAC-SHA256 enregistré
        S-->>B: Code
        B-->>U: Code valable 5 minutes
        U->>A: Code
        A->>S: POST /signup/verify (signupId, code)
        S-->>A: Code consommé
        U->>A: Mot de passe
        A->>S: POST /signup/complete (signupId, mot de passe)
        S->>K: Compte désactivé, mot de passe, rôle CLIENT
        S->>S: Fiche client
        S->>X: Comptes à 0 DH, association Telegram
        S->>K: Activer le compte
        S-->>A: Compte ouvert
    end
```

## Règles

| Élément | Règle |
| --- | --- |
| Lien | Jeton de 256 bits gardé haché, un seul usage, 15 minutes |
| Contact | `contact.user_id` égal à l’expéditeur et numéro identique à celui du site |
| Code | 6 chiffres, 5 minutes, un seul usage, 5 essais, valable pour le seul `signupId` du navigateur |
| Renvoi | Bouton du bot, après 60 secondes, 3 codes par heure et par numéro |
| `POST /signup` | 20 par minute au total. L’adresse IP annoncée par le client n’est pas utilisée |
| Journaux | Ni code, ni jeton, ni mot de passe, ni numéro complet |

## Reprise après une panne

Le code vérifié ouvre 15 minutes pour terminer. Si un service ne répond pas, la page propose de réessayer : chaque étape retrouve ce qui existe déjà et le compte Keycloak n’est activé qu’à la fin. Après ce délai, recommencer l’inscription reprend le même dossier. Un numéro n’est considéré comme client qu’une fois le compte activé.

## Droits

Le client Keycloak `customer-service` possède le seul rôle d’administration `manage-users`. Ce rôle permet de modifier tous les utilisateurs du realm : son secret est aussi sensible qu’un compte d’administration des utilisateurs. Les appels `/internal/**` exigent le rôle `SERVICE_INTERNE` et ne sont pas routés par la gateway.

**Code** · [SignupService.java](../../customer-service/src/main/java/badr/toubani/customerservice/signup/SignupService.java) · [AccountOpening.java](../../customer-service/src/main/java/badr/toubani/customerservice/signup/AccountOpening.java) · [SignupDialog.java](../../telegram-bot-service/src/main/java/badr/toubani/telegrambot/chat/SignupDialog.java) · [signup.ts](../../front-end/src/app/signup/signup.ts)
