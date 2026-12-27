# Images de E-Bank pour Azure Container Apps. A construire depuis la racine du projet :
#   docker build -f deploy/azure/Dockerfile --target backend -t ebank-backend .
#   docker build -f deploy/azure/Dockerfile --target keycloak -t ebank-keycloak .
#   docker build -f deploy/azure/Dockerfile --target postgres -t ebank-postgres .

FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY . .
RUN mvn -B -ntp -q package

# Les neuf services dans une seule image : le palier gratuit ne permet pas neuf conteneurs assez rapides
FROM eclipse-temurin:21-jre AS backend
WORKDIR /app
COPY --from=build /src/*-service/target/*-service-1.0.0.jar /app/
COPY config-repo config-repo
COPY deploy/azure/run-services.sh .
USER 1000
EXPOSE 9080
CMD ["bash", "run-services.sh"]

FROM quay.io/keycloak/keycloak:26.8.1 AS keycloak
COPY keycloak/ebank-realm-realm.json /opt/keycloak/data/import/
COPY keycloak/themes/ebank /opt/keycloak/themes/ebank
COPY deploy/azure/start-keycloak.sh /opt/keycloak/bin/
RUN /opt/keycloak/bin/kc.sh build --db=postgres
# seule la gateway, dans la meme replique, transmet les en-tetes du proxy
ENV KC_PROXY_HEADERS=xforwarded KC_PROXY_TRUSTED_ADDRESSES=127.0.0.1,::1
# un echec de connexion serait journalise avec l'identifiant, donc le numero de telephone
ENV KC_LOG_LEVEL=info,org.keycloak.events:error
ENTRYPOINT ["bash", "/opt/keycloak/bin/start-keycloak.sh"]

# Ancienne base sans volume : gardee le temps que l'application Azure passe a la base externe
FROM postgres:16-alpine AS postgres
COPY docker/postgres/init.sql /docker-entrypoint-initdb.d/
