# DEP-02 · Décaissement : l'argent remis au chef

> Ticket GitHub [#325](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/325) · Demandé par And-Matia le 24/12/2026 · Version visée : v1.7.0

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant que vendeuse, je veux noter l'argent que le chef prend dans la caisse pendant la journée, afin que le comptage du
soir tombe juste sans gonfler les dépenses.

## Critères d'acceptation

1. « Dépenses » et la clôture proposent « Dépense » ou « Décaissement » ; un décaissement demande le montant, la personne
   qui prend l'argent et la caisse, le motif est facultatif.
2. Un décaissement baisse les espèces attendues de sa caisse, sur une ligne à part de la clôture.
3. Il ne compte ni dans le total des dépenses, ni dans le net du jour, ni dans le tableau de bord.
4. L'administrateur est prévenu par la cloche : montant, personne, auteur de la saisie.
5. Seul l'administrateur annule un décaissement, avec un motif, tant que la journée est ouverte.

## Règles

- En espèces seulement ; sans le nom de la personne, le serveur refuse (422).
- L'argent retiré le soir ne se saisit pas : c'est « À retirer de la caisse », le compté moins le fond laissé (JR-06).
- Un décaissement après le comptage de la caisse demande de recompter.
