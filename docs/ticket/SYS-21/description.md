# SYS-21 · Liens faciles à toucher et titres dans l'ordre

> Ticket GitHub [#387](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/387) · Demandé par And-Matia le 29/12/2026 · Version visée : v2.0.0

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant que vendeuse, je veux ouvrir une ligne du premier coup au téléphone,
afin de ne pas toucher la ligne d'à côté.

## Le problème

- Des liens de tableau font 16 à 22 pixels de haut au téléphone.
- Production et Promotions passent du titre 1 au titre 3.

## Critères d'acceptation

1. Tout lien ou bouton seul dans une case de tableau fait au moins 24 pixels de haut.
2. Les cases à cocher des articles font 24 pixels.
3. Aucun écran ne saute un niveau de titre.

## Choix

- Un lien au milieu d'une phrase garde la taille du texte : la règle WCAG 2.5.8 le permet.

## Dépend de

- [SYS-15](../SYS-15/description.md)
