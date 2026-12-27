[Accueil E-Bank](../README.md) / Documentation

# Rapport technique · Gestion des demandes de crédit

Le projet suit un dossier depuis sa confirmation jusqu’à la restitution d’une décision motivée. La référence relie les écrans, les événements et les entrées d’audit. Le périmètre s’arrête à la décision. L’acceptation ne déclenche aucun mouvement sur le compte.

[Installation](installation.md) · [Vidéo](video/parcours.mp4) · [Captures](screens/README.md) · [Diagrammes](diagrams/README.md) · [Schémas](schemas/README.md) · [API](api.md) · [Tests](tests.md) · [Déploiement](deploiement.md)

## Parcours et responsabilités

| Étape | Fonctionnalités | Résultat observable |
| --- | --- | --- |
| 1 | [Connexion](features/connexion.md) et [comptes](features/comptes.md) | L’utilisateur retrouve son espace selon son rôle |
| 2 | [Formulaire Angular](features/credit.md) ou [association](features/association.md) et [bot Telegram](features/bot.md) | La demande confirmée reçoit une référence |
| 3 | [Tableau de bord](features/tableau-de-bord.md) et [décision](features/decision.md) | Le traitement fixe un statut final, un motif et un délai |
| 4 | [Diffusion Kafka](features/kafka.md) | Deux groupes lisent les mêmes événements à leur rythme |
| 5 | [Notifications](features/notifications.md) et [journal d’audit](features/audit.md) | Le client lit le résultat et le conseiller reconstitue le parcours |

## Découpage des services

![Vue d’ensemble des services](diagrams/architecture.png)

| Module | Port local | Responsabilité et stockage |
| --- | ---: | --- |
| [front-end](../front-end) | 4200 | Angular 22, espaces client et conseiller |
| [discovery-service](../discovery-service) | 9061 | Registre Eureka |
| [config-service](../config-service) | 9088 | Spring Cloud Config lit [config-repo](../config-repo) |
| [gateway-service](../gateway-service) | 9080 | Routage HTTP par nom Eureka |
| [customer-service](../customer-service) | 9081 | Profils clients dans H2 |
| [account-service](../account-service) | 9082 | Comptes dans H2, lecture des profils par OpenFeign |
| [credit-service](../credit-service) | 9083 | REST, serveur MCP, demandes, associations et outbox dans `credit_db` |
| [notification-service](../notification-service) | 9084 | Messages par client dans `notification_db` |
| [audit-service](../audit-service) | 9085 | Historique par référence dans `audit_db` |
| [telegram-bot-service](../telegram-bot-service) | 9086 | Dialogue en mémoire et client MCP |
| [ebank-common](../ebank-common) | — | Bibliothèque partagée pour les JWT, le topic et le contrat événementiel |

[Compose](../docker-compose.yml) expose PostgreSQL sur 5434, Kafka sur 9094 et Keycloak sur 8190. Les bases métier sont créées par [init.sql](../docker/postgres/init.sql). Le simulateur facultatif écoute sur 9097.

## Choix de conception et limites

**Deux entrées, une règle métier.** Le contrôleur REST tire l’identité du JWT. Les outils MCP résolvent l’expéditeur à partir de l’association Telegram. Les deux appellent [CreditRequestService](../credit-service/src/main/java/badr/toubani/creditservice/service/CreditRequestService.java). Les bornes affichées dans le formulaire sont aussi écrites dans le HTML. Après un changement de configuration, vérifier leur concordance.

**Cohérence du dossier.** Le service crédit est la source du statut courant. Un verrou en écriture protège la décision. Le dépôt Telegram réutilise un identifiant de confirmation. Le formulaire REST ne fournit pas cette clé. Après une réponse perdue, consulter les demandes existantes avant de soumettre à nouveau.

**Cohérence différée.** L’écriture locale de l’événement évite de dépendre de Kafka pendant la transaction métier. Une interruption entre l’envoi et le marquage peut produire un doublon. Chaque consommateur déduplique par identifiant. Une panne prolongée peut retarder tout le lot en attente. Voir les [séquences](diagrams/README.md) et le [test de reprise](tests.md).

**Portée de l’audit.** Le journal retrace les changements de crédit publiés. Les brouillons, connexions et lectures ne produisent pas ces événements. Le stockage de démonstration Azure est éphémère. Pour conserver un historique durable, il faudrait définir une politique de rétention, des sauvegardes et des contrôles d’accès adaptés.

## Origine des modules

Les modules client, compte, passerelle, configuration et découverte proviennent de [bank-account-service](https://github.com/toubani12/bank-account-service), migré vers Java 21 et Spring Boot 3.5. Les doublons de packages `net.youssfi` et l’exposition automatique des tables par Spring Data REST ont été retirés. La configuration reprend [bank-account-config](https://github.com/toubani12/bank-account-config) et l’organisation Maven de [sdia-billing-microservices](https://github.com/toubani12/sdia-billing-microservices).
