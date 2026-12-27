[E-Bank](../../README.md) / [Rapport](../README.md) / [API](../api.md)

# Notifications du client

## Retrouver la réponse du conseiller

Après traitement, ouvrir **Notifications**. Comparer la référence, la réponse et le motif avec le dossier dans **Mes crédits**. Le compteur correspond au nombre de messages retournés.

![Notification de décision](../../doc/screens/09-notification.png)

## Fonctionnement

Le groupe `notification-service` ignore les dépôts. Pour chaque décision, il recherche `eventId` avant d’enregistrer le message avec l’instant de l’événement. `GET /notifications` filtre par sujet Keycloak et trie les messages du plus récent au plus ancien. Angular interroge cette route toutes les cinq secondes.

## Point de contrôle

Si le statut a changé sans message, contrôler la publication et le consommateur. L’écran conserve la liste précédente en cas d’échec du rafraîchissement. Le [scénario de reprise](../tests.md) permet de distinguer retard et doublon.

**Code** · [DecisionConsumer.java](../../notification-service/src/main/java/badr/toubani/notificationservice/kafka/DecisionConsumer.java) · [NotificationController.java](../../notification-service/src/main/java/badr/toubani/notificationservice/web/NotificationController.java)
