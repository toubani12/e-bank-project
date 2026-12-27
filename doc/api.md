[Accueil](../README.md) / [Rapport](README.md) / [Schémas](schemas/README.md)

# Référence HTTP et MCP

Les chemins du tableau sont relatifs à `http://localhost:9080`. Angular leur ajoute `/api` puis le [proxy local](../front-end/proxy.conf.json) retire ce préfixe. Les appels métier utilisent `Authorization: Bearer <jeton>`. Voir les [routes de la gateway](../gateway-service/src/main/resources/application.yml) et le [client Angular](../front-end/src/app/core/api.ts).

| Méthode et chemin | Rôle | Résultat |
| --- | --- | --- |
| `POST /signup` | Public | Début d’[inscription](features/inscription.md) : `signupId` et lien Telegram, HTTP 201 |
| `POST /signup/verify` | Public, avec `signupId` | Vérifie le code reçu, HTTP 204 |
| `POST /signup/complete` | Public, avec `signupId` | Mot de passe et création du compte, HTTP 204 |
| `GET /customers/me` | CLIENT | Profil correspondant au nom de connexion |
| `GET /accounts/me` | CLIENT | Comptes du profil |
| `GET /customers`, `GET /customers/{id}` | CONSEILLER | Liste ou fiche client |
| `GET /accounts`, `GET /accounts/{id}` | CONSEILLER | Comptes enrichis ou détail |
| `POST /credit-requests` | CLIENT | Création, HTTP 201 |
| `GET /credit-requests/mine` | CLIENT | Demandes du sujet connecté |
| `GET /credit-requests/{reference}` | CLIENT propriétaire ou CONSEILLER | Dossier courant |
| `GET /credit-requests` | CONSEILLER | Dossiers par date de dépôt |
| `GET /credit-requests/stats` | CONSEILLER | Compteurs et délai moyen |
| `PUT /credit-requests/{reference}/decision` | CONSEILLER | Dossier après décision |
| `GET /telegram-link` | CLIENT | État de l’association |
| `POST /telegram-link/code` | CLIENT | Code, expiration et nom du bot |
| `DELETE /telegram-link` | CLIENT | Suppression de l’association |
| `GET /notifications` | CLIENT | Messages du sujet connecté |
| `GET /audit/{reference}` | CONSEILLER | Chronologie de la référence |

## Exemple de dépôt et de décision

Dans un environnement local de test, fournir les jetons des deux sessions dans `CLIENT_TOKEN` et `ADVISOR_TOKEN`. Conserver la valeur de `reference` renvoyée au dépôt dans `REF` avant la décision. Ces opérations modifient les données.

```bash
BASE=http://localhost:9080
curl -i "$BASE/credit-requests" \
  -H "Authorization: Bearer $CLIENT_TOKEN" -H 'Content-Type: application/json' \
  -d '{"amount":80000,"durationMonths":36}'
```

```bash
curl -i -X PUT "$BASE/credit-requests/${REF:?reference requise}/decision" \
  -H "Authorization: Bearer $ADVISOR_TOKEN" -H 'Content-Type: application/json' \
  -d '{"accepted":true,"reason":"Dossier complet"}'
```

Pour un refus, passer `accepted` à `false` et fournir le motif. La liste et les statistiques acceptent `from` inclus et `to` exclu. Exemple pour un jour UTC avec une seule demande acceptée en quatre minutes, `GET /credit-requests/stats?from=2026-12-22T00:00:00Z&to=2026-12-23T00:00:00Z` peut renvoyer ce JSON.

```json
{"pending":0,"accepted":1,"refused":0,"averageDecisionSeconds":240}
```

## Interpréter une erreur

| HTTP | Situation à vérifier |
| --- | --- |
| 400 | Montant, durée, motif, numéro ou code invalide |
| 401 | Jeton absent ou non accepté |
| 403 | Rôle insuffisant ou dossier d’un autre client |
| 404 | Référence inconnue sur la route de détail ou de décision |
| 409 | Décision déjà enregistrée ou compte déjà créé |
| 429 | Trop d’inscriptions dans la même minute |
| 503 | Profil inaccessible, ou création de compte interrompue à réessayer |

## Outils internes

Le bot utilise son compte de service `telegram-bot` avec le rôle `TELEGRAM_BOT`. Le serveur MCP de crédit écoute sur `/mcp` sans route dans la passerelle. Les [trois outils](../credit-service/src/main/java/badr/toubani/creditservice/mcp/CreditTools.java) renvoient soit un nom (`linkTelegramAccount`, `getLinkedCustomer`), soit une référence et un statut (`submitCreditRequest`). Voir la [séquence Telegram](diagrams/README.md).

Les chemins `/internal/**` exigent un jeton de service avec le rôle `SERVICE_INTERNE` et ne sont pas routés : étapes Telegram de l’inscription dans customer-service, ouverture des comptes dans account-service, association dans credit-service.
