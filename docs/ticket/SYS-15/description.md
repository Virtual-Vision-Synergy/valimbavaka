# SYS-15 · Nombre de lignes par page dans les tableaux

> Ticket GitHub [#290](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/290) · Demandé par And-Matia le 24/12/2026

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant qu'utilisateur, je veux choisir le nombre de lignes affichées et atteindre toutes les lignes d'une liste, afin
de travailler sans que des données restent cachées.

## Critères d'acceptation

1. Chaque tableau paginé propose « Lignes par page » : 10, 20, 50 ou 100 (12, 24, 48 ou 96 pour les cartes).
2. Changer ce nombre garde à l'écran la première ligne affichée, en une seule lecture.
3. Le choix est gardé par liste, sur le poste. Sans stockage local ou avec une valeur abîmée, l'écran part de sa
   taille habituelle.
4. Les listes qui peuvent grandir ont une pagination : journal, stocks, alertes de seuil, réceptions fournisseur,
   lignes d'inventaire, lots de production, sorties shooting, mouvements d'un article.
5. Les compteurs et les totaux d'un écran portent sur toutes les lignes, pas sur la page affichée.
6. Un écran qui lisait seulement les 100 premières lignes les lit toutes.
7. L'écran reste utilisable à 1366 px et à 390 px, en français et en malgache.

## Hors périmètre

- Le choix d'une période (du … au …) pour le journal, les ventes et les transferts.
- Le tri des colonnes ; la caisse, la clôture et le tableau de bord.

## Dépend de

- [ART-06](../ART-06/description.md), [PRD-03](../PRD-03/description.md), [STK-04](../STK-04/description.md)
