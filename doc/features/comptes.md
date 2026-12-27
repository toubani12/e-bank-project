[E-Bank](../../README.md) / [Rapport](../README.md) / [API](../api.md)

# Clients et comptes

## Lire ses soldes

Dans **Mes crédits**, repérer les soldes en haut de l’écran. **Compte courant** vient du type `CURRENT_ACCOUNT` et **Compte épargne** du type `SAVING_ACCOUNT`. L’écran charge les comptes à son ouverture.

![Comptes et crédits des deux canaux](../../doc/screens/06-espace-client.png)

## Fonctionnement

`GET /accounts/me` transmet le jeton par OpenFeign à `GET /customers/me`. Le profil est recherché par nom de connexion, puis le service comptes sélectionne les lignes de ce client par `customerId`. Les deux applications utilisent des bases PostgreSQL distinctes. Un client [inscrit](inscription.md) reçoit un compte courant et un compte épargne à 0 DH.

Pour le conseiller, les routes de liste et de détail des comptes enrichissent les résultats avec la fiche client.

## Point de contrôle

Si le profil ne peut pas être chargé par Feign, `/accounts/me` répond 503. Vérifier d’abord le service client et la correspondance du nom de connexion.

**Code** · [AccountRestController.java](../../account-service/src/main/java/badr/toubani/accountservice/web/AccountRestController.java) · [CustomerRestController.java](../../customer-service/src/main/java/badr/toubani/customerservice/web/CustomerRestController.java)
