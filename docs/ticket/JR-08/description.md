# JR-08 · Clôture : corriger le stock selon le comptage du soir

> Ticket GitHub [#283](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/283) · Décidé par And-Matia le 24/12/2026 · Version visée : v1.5.0

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant qu'administrateur, je veux que le comptage du soir corrige le stock, afin que la page Stocks montre ce qu'il y a
vraiment en boutique le lendemain.

## Critères d'acceptation

1. Au verrouillage de la journée en cours, le stock de chaque ligne comptée devient la quantité comptée.
2. L'écart et son motif restent visibles sur la clôture, au journal et dans les exports.
3. La confirmation annonce combien de lignes seront corrigées.
4. Une journée oubliée, clôturée plus tard, ne corrige pas le stock.

## Règles

- La vendeuse verrouille, donc corrige le stock : l'administrateur relit les écarts au journal ou dans l'export.
- Il faut compter après la dernière vente : le comptage remplace le stock du moment du verrouillage.
- Les journées verrouillées avant la v1.5.0 ne sont pas reprises : un inventaire corrige leur stock.

## Dépend de

- [JR-06](../JR-06/description.md), [JR-07](../JR-07/description.md), [STK-01](../STK-01/description.md)
