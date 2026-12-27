[E-Bank](../../README.md) / [Rapport](../README.md) / [API](../api.md)

# Journal d’audit

## Reconstituer un dossier

Depuis le tableau de bord, ouvrir un dossier pour lire son historique, ou saisir une référence dans **Journal d’audit** puis choisir **Afficher l’historique**. Comparer dépôt et décision en suivant l’acteur, le canal, le statut et le motif.

![Historique du dossier](../../doc/screens/10-audit.png)

## Fonctionnement

Le groupe `audit-service` traite les deux types d’événements. L’acteur est `clientUsername` au dépôt et `decidedBy` à la décision. Le canal reste celui du dépôt. `occurredAt` date le fait métier et `recordedAt` date son enregistrement par l’audit.

`GET /audit/{reference}` est réservé au conseiller. Les lignes sont triées par `occurredAt` et dédupliquées par `eventId`.

## Point de contrôle

Une seule ligne est normale pour un dossier en attente. Une liste vide peut indiquer une référence inconnue ou un retard de consommation. Relancer la recherche après vérification de la référence.

**Code** · [AuditConsumer.java](../../audit-service/src/main/java/badr/toubani/auditservice/kafka/AuditConsumer.java) · [AuditController.java](../../audit-service/src/main/java/badr/toubani/auditservice/web/AuditController.java)
