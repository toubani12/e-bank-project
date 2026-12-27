[E-Bank](../README.md) / [Rapport](README.md) / Installation

# Lancer la plateforme

Utiliser Bash, Docker avec Compose, Maven, un JDK 21 et npm. Le [verrou npm](../front-end/package-lock.json) indique pour Angular CLI `^22.22.3 || ^24.15.0 || >=26.0.0`. Sous Windows, privilégier WSL avec l’intégration Docker et une copie du dépôt dans le système Linux pour les scripts Bash.

```bash
git clone https://github.com/toubani12/e-bank-project.git
cd e-bank-project
java -version
mvn -v
node -v
docker compose version
```

## Choisir un canal

Angular fonctionne sans jeton de bot. Pour essayer Telegram, copier [.env.example](../.env.example) vers `.env` à la racine si le fichier est absent. Ne garder qu’une affectation par variable, sans commentaire en fin de ligne.

Créer le bot avec `/newbot` chez @BotFather. L’[inscription](features/inscription.md) a besoin du bot. Conserver `https://api.telegram.org` et renseigner `TELEGRAM_BOT_TOKEN` et `TELEGRAM_BOT_USERNAME` dans le fichier ignoré par Git. Redémarrer les services concernés après modification. Telegram n’accepte qu’une instance par jeton : arrêter le backend en ligne ou utiliser un second bot pour les essais locaux.

## Démarrer

Depuis la racine, exécuter `mvn package` puis `./scripts/start.sh`. Le [script](../scripts/start.sh) démarre Compose, attend l’infrastructure et lance neuf JVM. Refaire le package après une modification Java, car le script réutilise les JAR présents.

Avec IntelliJ IDEA, lancer `docker compose up -d --wait`, importer le [POM racine](../pom.xml) et choisir **E-Bank (tous les services)**. Utiliser une seule méthode de démarrage à la fois. Avec un volume PostgreSQL créé avant l’inscription, lancer une première fois `./scripts/start.sh` : il ajoute les bases manquantes.

Dans un autre terminal, lancer `cd front-end && npm ci && npm start`. Attendre l’enregistrement dans [Eureka](http://localhost:9061) avant d’ouvrir [Angular](http://localhost:4200).

| Identifiant local | Profil | Usage |
| --- | --- | --- |
| `client1` | Badr Eddine Toubani | Déposer une demande |
| `client2` | Mohamed Elyoussefi | Vérifier l’isolation des dossiers |
| `conseiller1` | Salma Bennani | Traiter et auditer |

Les trois comptes utilisent `1234` en local. La [console Keycloak locale](http://localhost:8190) utilise `admin` / `admin`. Réserver ces valeurs et le secret de développement du bot aux essais locaux.

## Diagnostic

| Symptôme | Première vérification |
| --- | --- |
| Connexion impossible | `docker compose ps`, puis le [realm](http://localhost:8190/realms/ebank-realm/.well-known/openid-configuration) et [config.json](../front-end/public/config.json) |
| Erreur 503 | Vérifier dans Eureka si le service cible est enregistré, puis lire `.run-local/<service>.log` avec le démarrage Bash |
| Chat silencieux | Vérifier les variables du bot et qu’aucune autre instance n’utilise le même jeton, puis relancer `./scripts/stop.sh telegram-bot-service` et `./scripts/start.sh telegram-bot-service` |
| Décision visible sans notification | Contrôler la [publication](features/kafka.md), puis le groupe `notification-service` |

## Modifier le realm

Keycloak enregistre le realm dans `keycloak_db` au premier démarrage. Ensuite, `--import-realm` ignore [ebank-realm-realm.json](../keycloak/ebank-realm-realm.json). Appliquer le même changement dans la console locale ou avec `kcadm.sh`, et le reporter dans le fichier pour les nouvelles installations.

```bash
docker compose exec keycloak bash -c '/opt/keycloak/bin/kcadm.sh config credentials --server http://localhost:8080 --realm master --user admin --password admin && /opt/keycloak/bin/kcadm.sh update realms/ebank-realm -s accessTokenLifespan=600'
```

## Arrêt

`./scripts/stop.sh` arrête les processus suivis par le script et suspend Compose. Avec IntelliJ, arrêter les JVM puis lancer `docker compose stop`. Fermer aussi le terminal Angular avec Ctrl+C.

> **Perte de données** — `docker compose down -v` supprime les volumes locaux. Réserver cette commande à une remise à zéro volontaire.
