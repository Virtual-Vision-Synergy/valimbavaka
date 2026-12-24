# JR-13 · Écart de stock exact et écrans vérifiés un par un

> Ticket GitHub [#332](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/332) · Demandé par And-Matia le 24/12/2026 · Version visée : v1.8.2

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant qu'administrateur, je veux que l'écart de stock du tableau de bord soit exact et que chaque écran soit lisible
sur ordinateur et sur téléphone, afin de me fier aux chiffres sans recalculer.

## Critères d'acceptation

1. L'écart d'une ligne comptée est celui mesuré au comptage : une vente faite ensuite ne le change pas.
2. Les manques et les surplus sont montrés côte à côte (−2 / +2), jamais compensés à 0.
3. Les montants du journal de clôture sont écrits à la française (486 500 Ar).
4. Contraste d'au moins 4,5:1 en clair et en sombre ; l'inventaire sans session a un titre ; la carte des espèces est
   une liste valide.
5. Sur téléphone, « Annuler » est entier dans Dépenses et Décaissements.
6. Chaque canal de vente a sa couleur au tableau de bord.
