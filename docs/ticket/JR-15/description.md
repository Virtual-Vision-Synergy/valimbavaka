# JR-15 · Clôturer d'abord la journée restée ouverte

> Ticket GitHub [#342](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/342) · Demandé par And-Matia le 26/12/2026 · Correctif 1 de la revue du 26/12/2026

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant qu'administrateur, je veux qu'une journée oubliée soit clôturée avant les suivantes, afin que son argent soit
toujours compté.

## Le problème

Le fond du matin vient de la dernière journée clôturée. Si la veille est restée ouverte, ses espèces manquent dans
l'attendu du jour.

| Ligne | Montant |
|---|---|
| Espèces réellement dans la caisse | 272 000 Ar |
| Espèces attendues avant le correctif | 132 000 Ar |
| Faux surplus | 140 000 Ar |

## Critères d'acceptation

1. Verrouiller une journée ou préparer un décaissement est refusé (409) tant qu'une journée plus ancienne est ouverte.
2. Le message nomme la journée à clôturer et un bouton y mène.
3. L'écran d'ouverture rappelle la journée restée ouverte dès le matin.
4. Compter, enregistrer et vendre restent possibles.
5. Une journée ouverte plus ancienne que la dernière clôture ne bloque rien : cette clôture a déjà compté son argent.
   Elle reste signalée.

## Hors périmètre

- Retrouver le montant de la veille quand des ventes ont déjà eu lieu : la vendeuse retire les espèces du jour.
