[E-Bank](../../README.md) / [Rapport](../README.md) / [API](../api.md)

# Tableau de bord et statistiques

## Interpréter les chiffres

Avec `conseiller1`, choisir une période de dépôt. Vérifier les trois compteurs et la liste, puis cliquer sur **Toutes les dates** pour réinitialiser le filtre. **Traiter** ouvre le formulaire de [décision](decision.md).

![Compteurs et filtres du conseiller](../../doc/screens/08-tableau-de-bord.png)

## Fonctionnement

La liste et `/credit-requests/stats` partagent le filtre sur `createdAt`. Angular convertit le début de la première journée et le début du lendemain de la dernière journée en instants UTC. L’API inclut `from` et exclut `to`. La vue recharge les données toutes les cinq secondes.

Le délai moyen divise la somme des délais en secondes par le nombre de dossiers acceptés ou refusés, avec division entière. Pour deux délais de 60 et 121 secondes et un dossier en attente, la valeur est 90 secondes.

## Point de contrôle

Sans décision sur les dossiers sélectionnés, `averageDecisionSeconds` vaut `null` et la carte affiche un tiret. Une décision prise aujourd’hui sur un ancien dépôt ne figure pas dans le filtre des dépôts du jour.

**Code** · [advisor-space.ts](../../front-end/src/app/advisor/advisor-space.ts) · [CreditRequestService.java](../../credit-service/src/main/java/badr/toubani/creditservice/service/CreditRequestService.java)
