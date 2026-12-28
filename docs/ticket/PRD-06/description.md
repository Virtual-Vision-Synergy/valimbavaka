# PRD-06 · Reporter le coût d'un lot sur la fiche du produit

> Ticket GitHub [#360](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/360) · Demandé par And-Matia le 28/12/2026 · Lot 2 de la revue du 26/12/2026

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant qu'administrateur, je veux reporter le coût d'un lot terminé sur la fiche du produit fabriqué, afin que la marge
des ventes et la valeur du stock soient justes.

## Le problème

Un lot terminé fige son coût de revient (PRD-02), mais la fiche du produit garde l'ancien coût, ou reste vide. Les ventes
et la valeur du stock utilisent la fiche.

## Critères d'acceptation

1. Après un lot terminé dont le coût diffère de la fiche, l'administrateur voit les deux montants et un bouton « Mettre à
   jour la fiche ». Rien ne change sans son accord.
2. La page du lot fait la même proposition, seulement pour le dernier lot terminé du produit.
3. Rien n'est proposé pour un lot non terminé, annulé, ou dont une matière n'a pas de coût.
4. Une vendeuse ne voit ni la proposition ni les montants.
5. Les ventes déjà enregistrées avec un coût le gardent.

## Hors périmètre

- La main-d'œuvre et l'énergie : le coût d'un lot ne compte que les matières.
- Un coût moyen entre plusieurs lots : la fiche prend le coût du dernier.
- Prévenir l'administrateur quand une vendeuse termine un lot : il voit la proposition en ouvrant le lot.
