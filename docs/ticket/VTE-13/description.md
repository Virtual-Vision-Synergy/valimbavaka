# VTE-13 · Détail des paiements dans les ventes

> Ticket GitHub [#309](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/309) · Demandé par And-Matia le 24/12/2026 · Version visée : v1.6.0

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant que vendeuse ou administrateur, je veux voir dans l'écran Ventes combien a été payé en espèces, en MVola, en
Orange Money et par carte, vente par vente et pour la journée, afin de ne pas devoir attendre la clôture.

## Ce qui n'allait pas

- La liste nommait les moyens de paiement sans leur montant, et ne montrait plus rien sur téléphone.
- Le total de la journée par moyen n'existait que dans la caisse de clôture.

## Critères d'acceptation

1. Chaque ligne de la liste montre le montant payé avec chaque moyen, à 1366 px sans élargir le tableau, et à 390 px.
   Sur un écran étroit, une vente payée avec un seul moyen montre son nom sous le total.
2. Le détail de la vente donne le montant de chaque moyen, même s'il n'y en a qu'un.
3. Au-dessus de la liste, un bloc donne pour chaque moyen le total du jour et le nombre de ventes ; il suit les filtres
   jour, canal et vendeuse.
4. Les totaux suivent les règles de la clôture ; prestations du salon et remboursements y sont écrits à part.
5. Toucher un moyen ne garde que les ventes payées avec lui, même en partie, avec la pagination du serveur.
6. Tant que la journée est ouverte, un compte sans la permission `days.review-gaps` ne reçoit pas le total des
   espèces ; l'écran dit pourquoi.

## Hors périmètre

- L'argent reçu et la monnaie rendue : la vente ne les enregistre pas.
- Une colonne par moyen dans le livre des ventes, qui écrit déjà les montants d'un paiement partagé.

## Dépend de

- [VTE-05](../VTE-05/description.md), [VTE-07](../VTE-07/description.md), [VTE-12](../VTE-12/description.md),
  [JR-06](../JR-06/description.md), [SRV-05](../SRV-05/description.md)
- JR-09, qui crée la permission `days.review-gaps` : **à fusionner avant ce ticket**.
