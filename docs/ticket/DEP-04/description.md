# DEP-04 · Préparer un décaissement à la clôture

> Ticket GitHub [#335](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/335) · Demandé par And-Matia le 26/12/2026 · Version visée : v1.9.0

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant que vendeuse, je veux préparer à la clôture la somme à remettre au chef, afin qu'elle sorte de la caisse et que
le lendemain commence avec le fond gardé seulement.

## Critères d'acceptation

1. Un décaissement est Préparé, Effectué ou Annulé. Saisi par un administrateur, il est Effectué tout de suite.
2. À la clôture, après le comptage, « Préparer un décaissement » demande une seule somme, au plus les espèces comptées. Le fond de demain se calcule tout seul.
3. L'argent préparé sort de la caisse : le lendemain n'a plus de « Pas encore remis hier ».
4. Seul un administrateur confirme, avec le montant reçu. Une différence devient un écart à vérifier, au nom de la personne qui a préparé.
5. Les décaissements préparés sont listés « En attente de remise », avec une notification.
6. La vendeuse annule avant le verrouillage, ensuite seulement un administrateur : l'argent revient dans la caisse du jour ouvert.
7. Sans rien de préparé, un avertissement précède le verrouillage. Les ventes et le net du jour ne changent pas.

## Exemple

| Ligne | Montant |
|---|---|
| Espèces attendues et comptées | 963 420 Ar |
| Décaissement préparé | 929 420 Ar |
| Fond de demain matin | 34 000 Ar |

> Depuis [JR-14](../JR-14/description.md), on écrit le fond gardé et la somme à préparer se calcule.

Remplace le champ « Fond de caisse gardé » de [JR-12](../JR-12/description.md) et complète
[DEP-03](../DEP-03/description.md) : la vendeuse prépare, elle ne décaisse toujours pas.
