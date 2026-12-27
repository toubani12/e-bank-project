[E-Bank](../../README.md) / [Rapport](../README.md) / [API](../api.md)

# Décision motivée

## Traiter un dossier en attente

Cliquer sur **Traiter**, vérifier le client, le montant et la durée. Saisir un motif ou choisir une suggestion, puis choisir **Accepter** ou **Refuser**. **Fermer** quitte le panneau sans enregistrer de décision.

![Motif de la décision](../../doc/screens/07-decision.png)

## Fonctionnement

`PUT /credit-requests/{reference}/decision` exige un motif non vide de 500 caractères au maximum dans les deux cas. Le dépôt est chargé avec un verrou `PESSIMISTIC_WRITE`. Le service inscrit le statut final, le motif nettoyé, le conseiller, l’instant et le délai écoulé en secondes. Il écrit aussi l’événement dans l’outbox.

## Point de contrôle

Un motif blanc donne 400, une référence inconnue 404 et une seconde décision valide sur la même référence 409. Actualiser le tableau pour voir le statut retenu.

**Code** · [CreditRequestRepository.java](../../credit-service/src/main/java/badr/toubani/creditservice/repository/CreditRequestRepository.java) · [CreditRequestService.java](../../credit-service/src/main/java/badr/toubani/creditservice/service/CreditRequestService.java)
