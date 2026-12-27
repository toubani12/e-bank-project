[Accueil](../README.md) / [Rapport](README.md) / [Installation](installation.md)

# Scénarios de démonstration

[▶ Vidéo, 2 min 58](video/demonstration.mp4) · Enregistrée en local avec le vrai bot Telegram, car deux scénarios arrêtent un service.

| Vidéo | Scénario | Résultat attendu |
| --- | --- | --- |
| 0:00 | Avec `client1`, déposer 80 000 DH sur 36 mois dans Angular | Référence A en attente |
| 0:24 | Obtenir un code et envoyer `/start CODE` au bot | Compte Telegram associé |
| 0:30 | Envoyer `/credit`, `30000`, `12`, puis `/annuler` | Aucune demande créée |
| 0:56 | Envoyer `/credit`, `50000`, `24`, puis **Confirmer** | Référence B, canal Telegram |
| 1:15 | Ouvrir l’espace de `client1`, puis celui de `conseiller1` | A et B visibles des deux côtés |
| 1:28 | Lire B avec `client2`, puis lire les statistiques et décider avec `client1` | Trois réponses 403 |
| 1:50 | Arrêter les notifications, puis accepter B | Tableau de bord et statut à jour, aucune notification |
| 2:17 | Redémarrer les notifications | La notification de B arrive |
| 2:27 | Rejouer l’événement de décision | Toujours une seule notification |
| 2:47 | Ouvrir le journal d’audit de B | Le dépôt puis la décision |

## Inscrire deux clients

1. Avec deux comptes Telegram, suivre l’[inscription](features/inscription.md) pour deux numéros. Deux comptes à 0 DH apparaissent pour chacun.
2. Déposer une demande dans Angular et une autre avec `/credit` pour chaque client. Chacun voit ses deux demandes, et reçoit un 403 sur celles de l’autre.
3. Recommencer avec un numéro déjà inscrit : la page affiche la même réponse et le bot annonce le compte existant sans envoyer de code.

## Arrêter et reprendre les notifications

```bash
./scripts/stop.sh notification-service     # avant la décision
./scripts/start.sh notification-service    # après la décision
```

## Rejouer un événement

```bash
./scripts/replay.sh CR-...                 # référence B
```

Le script renvoie l’événement déjà publié et affiche son `eventId`. Le journal `.run-local/notification-service.log` indique ensuite « deja traite, ignore ».

![Rejeu sans doublon](screens/12-rejeu.png)

## Vérifier les droits

![Accès refusés par l’API](screens/11-acces-refuses.png)

Les routes et les rôles sont décrits dans l’[API](api.md).

## Tests automatiques

`mvn test` couvre les limites de saisie, la propriété du dossier, la décision définitive, l’association à usage unique, le délai moyen, les doublons et le dialogue Telegram. Pour l’inscription : expiration, code faux, cinq essais simultanés ou non, réutilisation, renvois, contact d’un tiers, autre numéro, compte existant, reprise après une panne et accès aux routes internes. `cd front-end && npm ci && npm run build` vérifie le front.
