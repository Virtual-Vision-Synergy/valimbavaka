# STK-07 · Corriger une réception, un inventaire ou un lot

> Ticket GitHub [#292](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/292) · Relevé pendant la vérification complète du 24/12/2026

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant qu'administrateur, je veux corriger une erreur de réception, d'inventaire ou de production sans tout refaire,
afin que le stock et les coûts restent justes.

## Critères d'acceptation

1. L'administrateur corrige la quantité ou le coût d'une ligne de réception, avec un motif. Seule la différence bouge,
   dans l'emplacement qui la contient encore.
2. Annuler une réception remet en attente le bon qu'elle avait clos.
3. Une livraison incomplète montre l'écart avec le bon, avant et après la validation.
4. Quand le coût reçu n'est pas celui de la fiche, l'administrateur peut mettre la fiche à jour. Rien ne change sans son
   accord et une vendeuse n'en voit rien.
5. La clôture d'un inventaire applique l'écart mesuré au comptage de chaque article : les mouvements faits depuis sont
   gardés.
6. Seul un administrateur peut être responsable d'un comptage, car lui seul ouvre la feuille.
7. Les coûts d'un lot sont cachés aux vendeuses.
8. L'administrateur annule un lot terminé : le stock revient comme avant, si le produit fini est encore à l'entrepôt.
9. Une fraction de pièce est refusée au transfert, en production et au comptage. Un article ne passe pas « à la pièce »
   tant qu'un emplacement en contient une fraction.
10. L'ouverture de la journée ne se bloque plus avec un autre mouvement enregistré au même moment.

## Hors périmètre

- Plusieurs réceptions pour un même bon ; annulation d'un lot planifié ou en cours.
- Shooting (SRV-05) et clôture de journée (JR-08, JR-09).

## Dépend de

- [STK-05](../STK-05/description.md), [STK-06](../STK-06/description.md), [INV-04](../INV-04/description.md),
  [JR-08](../JR-08/description.md), [PRD-05](../PRD-05/description.md), [SYS-13](../SYS-13/description.md)
