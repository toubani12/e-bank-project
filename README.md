<div align="center">

# E-Bank · Demandes de crédit

**Du dépôt à la décision, une seule référence pour suivre le dossier.**

[Application en ligne](https://ebank-toubani.vercel.app) · [Bot Telegram](https://t.me/EBank_SDIA_2026_bot) · [Vidéo · 32 s](doc/video/parcours.mp4) · [Guide local](doc/installation.md) · [Rapport technique](doc/README.md)

![Java 21](https://img.shields.io/badge/Java-21-173451?style=flat-square) ![Spring Boot 3.5](https://img.shields.io/badge/Spring_Boot-3.5-167354?style=flat-square) ![Angular 22](https://img.shields.io/badge/Angular-22-B62952?style=flat-square) ![Kafka](https://img.shields.io/badge/Kafka-credit--events-173451?style=flat-square) ![Keycloak](https://img.shields.io/badge/Keycloak-OIDC-167354?style=flat-square)

</div>

Le client dépose une demande dans Angular ou sur Telegram. Un conseiller examine le dossier et motive sa décision. Le client retrouve la réponse dans son espace, tandis que le **journal d’audit** conserve la chronologie du dépôt et de la décision.

[![Tableau de bord du conseiller avec compteurs et demandes par canal](doc/screens/08-tableau-de-bord.png)](doc/features/tableau-de-bord.md)

**[▶ Voir le parcours Angular](doc/video/parcours.mp4)** · Interface enregistrée avec des données simulées. [Les dix captures](doc/screens/README.md) illustrent aussi Keycloak et le simulateur Telegram. Le backend en ligne est démarré pour les démonstrations.

## Explorer par rôle

| Client | Conseiller | Équipe technique |
| --- | --- | --- |
| [Se connecter](doc/features/connexion.md) | [Filtrer les dossiers](doc/features/tableau-de-bord.md) | [Architecture et séquences](doc/diagrams/README.md) |
| [Consulter ses comptes](doc/features/comptes.md) | [Accepter ou refuser](doc/features/decision.md) | [API et autorisations](doc/api.md) |
| [Déposer et suivre un crédit](doc/features/credit.md) | [Consulter le journal](doc/features/audit.md) | [Modèle de données et événements](doc/schemas/README.md) |
| [Associer Telegram](doc/features/association.md) · [Utiliser le bot](doc/features/bot.md) | [Consulter les comptes via API](doc/api.md) | [Publication Kafka](doc/features/kafka.md) |
| [Lire une notification](doc/features/notifications.md) | [Rejouer la démo](doc/tests.md) | [Déployer sur Azure et Vercel](doc/deploiement.md) |

## Premier essai en local

Prévoir Docker avec Compose, Bash, un JDK 21, Maven et Node.js 24.15+ dans la série 24. Depuis la racine du dépôt, dans deux terminaux distincts, lancer les services puis Angular.

```bash
mvn package
./scripts/start.sh
```

```bash
cd front-end
npm ci
npm start
```

Ouvrir [localhost:4200](http://localhost:4200) avec `client1` puis, dans une fenêtre privée, `conseiller1`. Le mot de passe local est `1234`. Déposer **80 000 DH sur 36 mois**, conserver la référence et la sélectionner après la décision pour voir les deux événements.

[Configurer le simulateur ou IntelliJ](doc/installation.md) · [Exécuter les tests](doc/tests.md) · [Arrêter les services](doc/installation.md#arrêt)

## Architecture

[![Angular et Telegram convergent vers le service crédit. Kafka distribue les événements à deux consommateurs.](doc/diagrams/architecture.png)](doc/diagrams/README.md)

Le service crédit enregistre chaque changement avec son événement dans la même transaction. La publication Kafka est asynchrone. Une décision peut donc apparaître avant la notification correspondante. Le [rapport technique](doc/README.md) explique cette différence et les conditions de reprise.

---

Projet E-Bank · Master SDIA, ENSET · Pr. Mohamed YOUSSFI · Extension réalisée **Journal d’audit** · [Origine des modules](doc/README.md#origine-des-modules)
