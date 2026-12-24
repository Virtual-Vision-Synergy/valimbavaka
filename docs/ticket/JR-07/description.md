# JR-07 · Clôture : compter le stock reçu en boutique

> Ticket GitHub [#281](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/281) · Constaté en boutique le 23/12/2026 · Version visée : v1.5.0

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant que vendeuse, je veux que la clôture compte les articles reçus en boutique dans la journée, afin de ne pas
justifier un écart qui n'existe pas.

## Constat

Le stock théorique ignorait les réceptions, les productions et les corrections d'inventaire faites dans l'emplacement.
Exemple : 10 savons reçus en boutique, 3 vendus. Théorique affiché −3 au lieu de 7, écart de +10, clôture refusée sans
motif.

## Critères d'acceptation

1. La clôture affiche une colonne « Reçu » : réceptions, productions et corrections d'inventaire du jour.
2. Le théorique contient ces quantités ; un comptage égal au stock réel ne demande aucun motif.
3. Un vrai écart de comptage demande toujours un motif.

## Hors périmètre

- Un écart de comptage ne corrige pas le stock : seul un inventaire le fait (règle de [JR-06](../JR-06/guide.md)).

## Dépend de

- [JR-04](../JR-04/description.md), [JR-06](../JR-06/description.md), [STK-06](../STK-06/description.md)
