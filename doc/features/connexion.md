[E-Bank](../../README.md) / [Rapport](../README.md) / [API](../api.md)

# Connexion et rôles

## Se connecter avec deux profils

Choisir **Se connecter** sur l’accueil. Ouvrir Angular dans une fenêtre normale avec `client1` et dans une fenêtre privée avec `conseiller1`. La première affiche **Mes crédits**, la seconde **Tableau de bord**. La séparation des sessions évite que Keycloak réutilise le même compte.

![Connexion Keycloak](../../doc/screens/01-connexion.png)

## Fonctionnement

Angular charge `/config.json` et reprend la session Keycloak si elle existe, sinon il affiche l’accueil public. La connexion OIDC utilise PKCE S256. Angular vérifie si le jeton expire dans les 30 secondes avant un appel `/api`. En cas d’échec du renouvellement, il relance la connexion.

Les services métier valident le JWT. Le convertisseur traduit `realm_access.roles` en autorités Spring et prend `preferred_username` comme nom de connexion. Le service crédit utilise `sub` pour identifier le propriétaire.

Un client [inscrit par téléphone](inscription.md) se connecte avec son numéro, par exemple `+2126…`. Après cinq échecs, Keycloak bloque le compte une minute, puis plus longtemps.

## Point de contrôle

Avec `client2`, une demande appartenant à `client1` doit produire HTTP 403 sur la route de détail. Un client ne peut pas décider.

**Code** · [auth.ts](../../front-end/src/app/core/auth.ts) · [KeycloakJwtConverter.java](../../ebank-common/src/main/java/badr/toubani/common/security/KeycloakJwtConverter.java)
