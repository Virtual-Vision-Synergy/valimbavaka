# JR-09 · Clôture : compter à l'aveugle et vérifier les écarts

> Ticket GitHub [#288](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/288) · Décidé par And-Matia le 24/12/2026 · Version visée : v1.6.0

> Les critères 1 à 3 sont remplacés par [JR-11](../JR-11/description.md) : la vendeuse revoit tout et compte une fois.

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant qu'administrateur, je veux que les vendeuses comptent sans connaître la quantité attendue et expliquent chaque
écart, afin qu'un article vendu ou perdu ne disparaisse pas derrière « Erreur de saisie ».

## Critères d'acceptation

1. Aucun comptage n'est prérempli. Une vendeuse ne voit ni la quantité ni les espèces attendues.
2. Un premier comptage différent est à refaire une fois ; au second, l'écart est montré.
3. Une vendeuse choisit « Casse », « Vol ou perte » ou « Autre », et écrit ce qui s'est passé.
4. « Autre » attend l'approbation de l'administrateur ; les autres écarts sont à vérifier. La journée se verrouille quand même.
5. L'administrateur retrouve chaque écart dans « Écarts à vérifier », avec sa valeur, son auteur et des pistes, et décide
   du motif retenu.
6. Une vente, un transfert ou une dépense après le comptage le rend périmé : il faut recompter.

## Règles

- Un article en trop n'est ni cassé ni volé : seul « Autre » reste offert aux vendeuses.
- La décision est une trace : ni le stock, ni la caisse, ni les commissions ne changent.
- L'administrateur voit l'attendu, compte une seule fois et garde les cinq motifs ; ses propres écarts sont déjà vérifiés.
- Un écart vu puis corrigé par un second comptage reste montré à l'administrateur.

## Dépend de

- [JR-05](../JR-05/description.md), [JR-06](../JR-06/description.md), [JR-08](../JR-08/description.md)
