[Accueil](../../README.md) / [Rapport](../README.md) / [Schéma des événements](../schemas/README.md)

# Publication et reprise Kafka

À la création et à la décision, [CreditRequestService](../../credit-service/src/main/java/badr/toubani/creditservice/service/CreditRequestService.java) écrit le dossier et le JSON de son événement dans une transaction locale. La table `outbox_event` garde une trace des événements à publier.

## Configuration

| Réglage | Valeur | Emplacement |
| --- | --- | --- |
| Broker | Kafka 3.9 en mode KRaft, un nœud | [docker-compose.yml](../../docker-compose.yml) |
| Adresse | `localhost:9094` depuis l’hôte, `kafka:9092` entre conteneurs | `KAFKA_SERVERS` dans [application.yml](../../config-repo/application.yml) |
| Topic | `credit-events`, 3 partitions, une réplique | Déclaré par les services, création automatique désactivée |
| Clé | Référence de la demande | Garde l’ordre des événements d’un dossier |
| Groupes | `notification-service` et `audit-service` | Chacun lit tous les événements à son rythme |

## Cycle de publication

1. [OutboxPublisher](../../credit-service/src/main/java/badr/toubani/creditservice/service/OutboxPublisher.java) sélectionne au plus 50 lignes dont `publishedAt` est nul, dans l’ordre des identifiants. Il attend une seconde après chaque cycle.
2. Il envoie le JSON sur `credit-events` avec la référence en clé. Les événements du même dossier vont dans la même partition. Le topic est déclaré avec trois partitions et une réplique.
3. Après confirmation de l’envoi, il renseigne `publishedAt`. Si l’envoi échoue ou si l’attente dépasse dix secondes, il interrompt le lot et réessaie au cycle suivant.

Un arrêt entre confirmation et marquage peut entraîner une nouvelle livraison. Les groupes [audit-service](audit.md) et [notification-service](notifications.md) vérifient séparément `eventId`, clé primaire de leurs tables. Deux événements légitimes sur une référence ont deux identifiants différents.

## Observer en local

```bash
docker compose exec kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 \
  --topic credit-events --from-beginning --property print.key=true
```

Après un dépôt et une décision, rechercher la même clé et les types `CREDIT_REQUEST_CREATED` puis `CREDIT_REQUEST_DECIDED`. Arrêter le lecteur avec Ctrl+C. Les messages contiennent des identifiants et des motifs, à garder dans l’environnement de test.

Une panne du broker laisse les lignes en attente dans l’outbox. Une panne du seul consommateur de notifications laisse le groupe d’audit progresser. Le [protocole de test](../tests.md) couvre ce second cas.
