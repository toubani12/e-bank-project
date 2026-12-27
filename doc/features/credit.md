[E-Bank](../../README.md) / [Rapport](../README.md) / [API](../api.md)

# Dépôt et suivi dans Angular

## Créer une demande

1. Saisir **80 000 DH** et **36 mois** dans **Mes crédits**.
2. Choisir **Vérifier la demande**. Vérifier le récapitulatif ou revenir avec **Modifier**.
3. Cliquer sur **Déposer la demande**. Copier la référence affichée et suivre le dossier du dépôt à la décision.

![Confirmation du montant et de la durée](../../doc/screens/02-confirmation-angular.png)

![Référence après dépôt](../../doc/screens/03-depot-angular.png)

## Fonctionnement

`POST /credit-requests` reçoit uniquement `amount` et `durationMonths`. Le serveur vérifie les [limites](../../config-repo/application.yml) de 1 000 à 500 000 DH inclus, avec deux décimales significatives au maximum après la virgule, et de 6 à 84 mois entiers. Il ajoute le propriétaire, le canal `ANGULAR` et le statut `EN_ATTENTE`.

La référence contient la date UTC et huit caractères hexadécimaux. `GET /credit-requests/mine` retourne les dépôts des deux canaux, du plus récent au plus ancien. L’écran interroge le serveur toutes les cinq secondes.

## Point de contrôle

Un montant de 999 DH ou une durée de 85 mois échouent à la validation. En cas de réponse perdue, consulter la liste avant de recommencer.

**Code** · [CreditRules.java](../../credit-service/src/main/java/badr/toubani/creditservice/service/CreditRules.java) · [client-space.ts](../../front-end/src/app/client/client-space.ts)
