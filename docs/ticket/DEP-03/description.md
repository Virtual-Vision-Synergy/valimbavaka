# DEP-03 · Décaissement réservé à l'administrateur

> Ticket GitHub [#328](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/328) · Demandé par And-Matia le 24/12/2026 · Version visée : v1.8.0

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant qu'administrateur, je veux être le seul à saisir un décaissement, afin qu'une vendeuse ne puisse pas expliquer un
manque dans la caisse par de l'argent « remis au chef ».

## Critères d'acceptation

1. Une vendeuse n'a plus le menu « Décaissements » ni le bouton « Saisir un décaissement » à la clôture.
2. Le serveur lui refuse la liste, le total, l'export, la saisie et l'annulation (403).
3. À la clôture, elle voit encore le montant déduit : sans lui, le montant attendu ne se comprendrait pas.
4. La phrase du comptage lui dit qu'un administrateur doit saisir le décaissement avant de compter.
5. Les décaissements déjà saisis par une vendeuse restent valables.

## Remplace

- DEP-02 donnait aux vendeuses la lecture et la saisie.
