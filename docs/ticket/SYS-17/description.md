# SYS-17 · Aucune vente perdue pendant une coupure, sessions qui tiennent

> Ticket GitHub [#303](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/303) · Demandé par And-Matia le 24/12/2026

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant que vendeuse, je veux que mes ventes faites pendant une coupure partent toutes seules au retour du serveur, afin
qu'aucune ne manque à la journée. En tant qu'administrateur, je ne veux pas verrouiller une journée incomplète.

## Critères d'acceptation

1. Une coupure, même longue, laisse la saisie « en attente », avec un essai au plus toutes les 30 secondes. Aucune
   opération ne passe devant, clôture comprise.
2. La clôture ne se verrouille pas tant que ce poste garde une saisie en attente ou à traiter, quel que soit le compte,
   et dit quoi faire.
3. La page Synchronisation dit ce qu'est chaque saisie : nature, articles, quantités, montant, heure. Aucune adresse.
4. Un abandon demande confirmation et laisse une trace au journal dès que le réseau le permet.
5. Une vente envoyée un autre jour que celui de sa saisie n'est pas enregistrée d'office : la personne l'apprend, puis la
   compte sur aujourd'hui ou l'abandonne.
6. Deux onglets qui renouvellent la session en même temps restent connectés. Un jeton réutilisé plus de 30 secondes après
   son remplacement ferme toujours la session.
7. Pendant un blocage, le bon mot de passe n'allonge pas l'attente. La page de connexion explique l'attente avec le même
   message, que le compte existe ou non.
8. Sur `localhost` ou `127.0.0.1`, couper le Wi-Fi ne met pas l'application hors ligne.

## Choix par défaut, à confirmer par le client

- Une vente d'un autre jour acceptée compte dans les chiffres et la caisse d'aujourd'hui.
- Seul un administrateur abandonne les saisies d'un autre compte.

## Hors périmètre

- Durée de conservation des clés d'idempotence et clé durable de la vente : [VTE-12](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/295).
- Saisies gardées sur un autre poste : la clôture ne voit que celles du poste où elle est faite.
- Recharger la page pendant que le serveur est arrêté : les saisies sont gardées, mais il faut se reconnecter ensuite.

## Dépend de

- [SYS-02](../SYS-02/description.md), [SYS-09](../SYS-09/description.md), [SYS-10](../SYS-10/description.md),
  [SYS-11](../SYS-11/description.md), [SYS-12](../SYS-12/description.md)
- [AUTH-01](../AUTH-01/description.md), [JR-06](../JR-06/description.md), [JNL-01](../JNL-01/description.md)
