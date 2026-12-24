# SYS-16 · Écrans : lisibilité et cohérence

> Ticket GitHub [#291](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/291) · Demandé par And-Matia le 24/12/2026 · Version visée : v1.6.0

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant que vendeuse ou administrateur, je veux que chaque écran se lise et se touche sans peine, sur le PC de la
boutique (1366 × 768) comme sur un téléphone (390 × 844), afin de travailler sans chercher ni deviner.

## Critères d'acceptation

1. Sur téléphone, aucun écran ne défile de côté : un tableau large se lit en fiches, chaque valeur avec son nom.
2. Aucun texte ni bouton n'est coupé ou recouvert (titres, recherche, fiche fournisseur, panneaux de détail).
3. Le menu montre toujours l'entrée de la page ouverte, même sur un écran de 768 px de haut.
4. Terminer un lot, qui ne s'annule pas, demande une confirmation.
5. Les textes disent les choses simplement, en français et en malgache : pas de mot anglais ni technique.
6. Le suivi des commissions s'ouvre sur une vendeuse au lieu d'une page vide.

## Hors périmètre

- Caisse ([#287](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/287)), clôture
  ([#288](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/288)), tableau de bord
  ([#289](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/289)), pagination
  ([#290](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/290)).
- Ordre des promotions et format des montants dans le journal (écrits par le serveur).

## Dépend de

- [SYS-13](../SYS-13/description.md), [SYS-14](../SYS-14/description.md)
