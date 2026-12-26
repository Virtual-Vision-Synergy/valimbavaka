# DEP-05 · Corriger un montant reçu mal tapé

> Ticket GitHub [#346](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/346) · Demandé par And-Matia le 26/12/2026 · Correctif 3 de la revue du 26/12/2026

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant qu'administrateur, je veux corriger le montant reçu d'une remise quand je l'ai mal tapé, afin que le total et
l'écart au nom de la vendeuse soient justes.

## Le problème

La vendeuse a préparé 929 420 Ar. À la confirmation, l'administrateur tape 92 942. L'application affiche un manque de
836 478 Ar au nom de la vendeuse. Une fois la journée clôturée, rien ne permet de le corriger.

## Critères d'acceptation

1. Un bouton « Corriger » sur chaque remise confirmée, réservé à l'administrateur.
2. Le nouveau montant et un motif sont obligatoires ; le même montant est refusé.
3. La correction marche aussi après la clôture et ne change aucune caisse.
4. L'écart suit le nouveau montant et repasse « à vérifier ». S'il n'y en a plus, il est fermé avec le motif.
5. L'ancien montant, le nouveau, le motif et l'auteur restent dans le journal.

## Hors périmètre

- Un décaissement saisi directement : il a déjà fait baisser la caisse de sa journée. Il s'annule et se refait tant que
  la journée est ouverte.
- Le montant préparé par la vendeuse : il vient de la clôture et ne change pas.
