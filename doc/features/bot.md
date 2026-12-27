[E-Bank](../../README.md) / [Rapport](../README.md) / [API](../api.md)

# Dépôt par le chatbot MCP

## Comparer annulation et confirmation

Après [association](association.md), envoyer `/credit`, puis `30000` et `12`. Envoyer `/annuler` au récapitulatif. Recommencer avec `50000` et `24`, puis choisir **Confirmer**. Vérifier dans Angular qu’une seule nouvelle ligne apparaît, avec le canal Telegram.

![Conversation avec le bot dans Telegram Web](../../doc/screens/05-chatbot.png)

## Fonctionnement

Le dialogue suit des étapes fixes, sans modèle de langage. Le bot garde le brouillon en mémoire et demande de corriger les valeurs invalides. Il appelle `submitCreditRequest(telegramUserId, amount, durationMonths, confirmationId)` après confirmation. Le serveur MCP retrouve le propriétaire et applique les règles du [dépôt](credit.md).

Le bot retire le brouillon avant l’appel pour éviter un double clic. En cas de nouvel essai après indisponibilité, le même identifiant de confirmation permet de retrouver la demande déjà créée pour ce client.

## Point de contrôle

Un redémarrage du bot efface un brouillon en mémoire. Si la confirmation avait déjà été envoyée, consulter les demandes avant de ressaisir le dossier.

**Code** · [Conversation.java](../../telegram-bot-service/src/main/java/badr/toubani/telegrambot/chat/Conversation.java) · [CreditTools.java](../../credit-service/src/main/java/badr/toubani/creditservice/mcp/CreditTools.java)
