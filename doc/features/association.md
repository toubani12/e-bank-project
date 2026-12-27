[E-Bank](../../README.md) / [Rapport](../README.md) / [API](../api.md)

# Association du compte Telegram

## Relier son identité

Dans l’onglet **Telegram**, choisir **Obtenir un code**. Envoyer `/start CODE` au bot en remplaçant CODE par la valeur affichée. Attendre que l’onglet indique l’association.

![Code à usage unique](../../doc/screens/04-code-telegram.png)

Un client [inscrit par téléphone](inscription.md) est déjà associé.

## Fonctionnement

`POST /telegram-link/code` remplace le précédent code du client. Sa durée de vie est de dix minutes. L’outil `linkTelegramAccount` normalise la saisie, vérifie l’expiration, consomme le code puis associe le compte à l’identifiant Telegram. L’outil `getLinkedCustomer` résout ensuite le nom du client.

`GET /telegram-link` retourne `linked` et `linkedAt`. **Dissocier le compte** appelle `DELETE /telegram-link` pour retirer le lien actif.

## Point de contrôle

Un code consommé, expiré ou remplacé est invalide. Générer un nouveau code depuis la session du client. Après dissociation, le bot doit demander une nouvelle association.

**Code** · [TelegramLinkService.java](../../credit-service/src/main/java/badr/toubani/creditservice/service/TelegramLinkService.java) · [CreditTools.java](../../credit-service/src/main/java/badr/toubani/creditservice/mcp/CreditTools.java)
