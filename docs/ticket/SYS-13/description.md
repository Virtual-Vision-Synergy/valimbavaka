# SYS-13 · Interface plus sobre, caisse sans défilement et coûts d'achat réservés

> Ticket GitHub [#276](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/276) · Demandé par And-Matia le 23/12/2026 · Version visée : v1.5.0

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant que vendeuse, je veux encaisser sans chercher le bouton, et en tant qu'administrateur je veux des écrans
sobres et garder les coûts d'achat pour moi, afin de travailler vite sans exposer mes marges.

## Critères d'acceptation

1. À la caisse, le paiement, le total et « Encaisser » restent visibles quel que soit le nombre d'articles, à
   1366 × 768 comme sur téléphone.
2. Un seul bouton, à gauche de la barre du haut, réduit le menu sur ordinateur et l'ouvre sur téléphone.
3. Les écrans et les notifications suivent un style plat : pas de dégradé, de flou ni de lueur, titres en casse de
   phrase, accords du pluriel corrects. Une notification ne recouvre pas « Encaisser ».
4. Une vendeuse ne reçoit ni le coût d'achat d'un article, ni la valeur du stock, ni le coût d'une réception.

## Choix par défaut, à confirmer par le client

- Le coût des matières premières d'un lot de production reste visible par une vendeuse (règle de PRD-05).
- Le ticket reste sur une seule page, sans étapes.

## Hors périmètre

- Heures du journal, affichées en UTC (JNL-03).

## Dépend de

- [VTE-01](../VTE-01/description.md), [VTE-10](../VTE-10/description.md), [STK-01](../STK-01/description.md),
  [STK-03](../STK-03/description.md), [STK-06](../STK-06/description.md), [SYS-04](../SYS-04/description.md)
