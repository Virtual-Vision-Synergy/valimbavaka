# DEP-02 · Décaissement : l'argent remis au chef

> Ticket GitHub [#325](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/325) · Demandé par And-Matia le 24/12/2026 · Version visée : v1.7.0

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant que vendeuse, je veux noter l'argent que le chef prend dans la caisse, à part des dépenses, afin que le comptage
du soir tombe juste sans gonfler les dépenses.

## Critères d'acceptation

1. Un écran « Décaissements » séparé des dépenses : saisie, liste, total de la période, export Excel et PDF.
2. Un décaissement demande la caisse, le montant et la personne (« Le chef » est proposé) ; le motif est facultatif.
   L'écran dit ce que la caisse contient et « Tout prendre » remplit le montant : le chef peut prendre toute la vente.
3. Il baisse les espèces attendues de sa caisse, sur une ligne à part de la clôture. Il ne compte ni dans les dépenses,
   ni dans le net du jour, ni dans le tableau de bord.
4. À la clôture, plus de « fond laissé pour demain » ni de « à retirer » : tout ce qui est compté reste dans la caisse et
   s'affiche comme « Fond de caisse (reste de vente) ». La journée suivante commence avec ce montant.
5. La clôture a un bouton « Saisir un décaissement » à côté de « Saisir une dépense ».
6. L'administrateur est prévenu par la cloche : montant, personne, auteur de la saisie.
7. Seul l'administrateur annule un décaissement, avec un motif, tant que la journée est ouverte.

## Règles

- En espèces seulement ; sans le nom de la personne, le serveur refuse (422).
- Le chef prend de l'argent le soir : on saisit le décaissement, puis on compte ce qui reste. Après le comptage, la caisse
  « a bougé » et se recompte.
- Une fois la journée verrouillée, le décaissement est refusé (409) : il se saisit le lendemain, sur la nouvelle journée.
