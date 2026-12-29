# STK-08 · Stock, réceptions et inventaire : chiffres justes

> Ticket GitHub [#381](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/381) · Demandé par And-Matia le 29/12/2026 · Version visée : v2.0.0

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant qu'administrateur, je veux un stock et des coûts qui disent vrai à chaque emplacement,
afin de décider sans recompter.

## Le problème

- Des ruptures sont annoncées à Livraison et au Salon pour des articles jamais gardés là.
- « Stock insuffisant » ne nomme pas l'article.
- Une réception corrigée dans un autre emplacement, puis annulée, laisse un stock faux.
- Un comptage hors ligne est comparé au stock du moment de l'envoi.
- Un lot dont une matière n'a pas de coût affiche un coût trop bas.

## Critères d'acceptation

1. Un article jamais passé par l'Entrepôt, la Livraison ou le Salon n'y compte pas en rupture ; la Boutique compte toujours.
2. Le refus nomme l'article et dit combien il en reste.
3. Annuler une réception reprend chaque quantité là où elle est vraiment entrée, corrections comprises.
4. Un comptage hors ligne est refusé (409) si l'article a bougé depuis : il faut recompter.
5. Recompter le même nombre rafraîchit l'heure du comptage.
6. L'export du stock contient les articles désactivés encore en stock, marqués « (Désactivé) ».
7. Un coût de matière manquant s'affiche « Inconnu », et la marge aussi.
8. Un lot ou une réception d'entre minuit et 3 h porte la date de Madagascar.

## Choix

- Le stock à l'heure exacte d'un comptage hors ligne ne peut pas être recalculé : une vente hors ligne est datée de son arrivée au serveur. D'où la demande de recomptage.
- Annuler une réception est refusé si les unités ne sont plus à l'emplacement où elles sont entrées.

## Dépend de

- [STK-07](../STK-07/description.md), [INV-04](../INV-04/description.md), [PRD-06](../PRD-06/description.md)
