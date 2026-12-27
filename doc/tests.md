[Accueil](../README.md) / [Rapport](README.md) / [Installation](installation.md)

# Validation et démonstration

## Vérifier les règles métier

Depuis la racine, lancer `mvn test` avec le JDK 21. Les suites couvrent le service crédit, le consommateur de décisions et le dialogue Telegram. Elles vérifient notamment les limites de saisie, la propriété du dossier, la décision définitive, l’association à usage unique, le calcul du délai et le traitement des doublons.

Pour compiler le client séparément, lancer `cd front-end && npm ci && npm run build`.

## Reproduire le parcours complet

Utiliser un environnement local isolé avec le [simulateur](installation.md), les services démarrés par `./scripts/start.sh` et Angular ouvert dans deux sessions. La [vidéo de 32 secondes](video/parcours.mp4) présente l’interface avec des données simulées. Le protocole ci-dessous ajoute le bot et la reprise Kafka.

| Étape | Action | Observation attendue |
| --- | --- | --- |
| 1 | Avec `client1`, déposer 80 000 DH sur 36 mois dans Angular | Nouvelle référence A en attente |
| 2 | Générer un code et envoyer `/start CODE` au simulateur | Association visible dans l’onglet Telegram |
| 3 | Envoyer `/credit`, `30000`, `12`, puis `/annuler` | Le nombre de demandes reste identique |
| 4 | Envoyer `/credit`, `50000`, `24`, puis confirmer | Nouvelle référence B de canal Telegram |
| 5 | Vérifier la visibilité avec `client2` et `conseiller1` | Le second client ne voit ni A ni B, le conseiller voit les deux |
| 6 | Lancer `./scripts/stop.sh notification-service`, puis accepter B avec un motif | Le dossier B est traité, A reste en attente |
| 7 | Lancer `./scripts/start.sh notification-service` | Une notification pour B apparaît chez `client1` après reprise |
| 8 | Consulter B depuis le tableau de bord | Le journal contient le dépôt et la décision, dans cet ordre |

## Automatiser et vérifier le rejeu

Depuis la racine, avec Node et les scripts Bash exécutables dans le même environnement Linux ou WSL, lancer la commande suivante. Angular peut rester fermé.

```bash
node scripts/scenarios.mjs
```

Le [script](../scripts/scenarios.mjs) crée ses propres dossiers, teste les rôles, arrête et relance le consommateur de notifications, puis republie le même événement Kafka. Il vérifie aussi les profils et l’enrichissement OpenFeign. Prévoir une base de démonstration et éviter toute modification concurrente pendant les mesures.

Le rejeu doit laisser **une notification et deux entrées d’audit** pour la référence traitée. Le script termine avec le code 0 si ses dix étapes réussissent. En cas d’interruption après l’arrêt du consommateur, le relancer avec `./scripts/start.sh notification-service` puis consulter `.run-local/notification-service.log`.
