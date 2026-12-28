# INV-06 · Un inventaire s'ouvre le jour du comptage

> Ticket GitHub [#356](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/356) · Demandé par And-Matia le 28/12/2026 · Lot 2 de la revue du 26/12/2026

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant qu'administrateur, je veux qu'un inventaire s'ouvre seulement le jour où l'on compte, afin qu'une erreur de
date n'arrête pas les ventes.

## Le problème

Une session ouverte bloque les ventes de ses articles dans l'emplacement, quelle que soit sa date de comptage. Ouverte
le 28/12 avec la date du 27/01, elle bloque la vente dès le 28/12, et l'écran n'en dit rien.

## Critères d'acceptation

1. Le serveur refuse (422) une date de comptage autre qu'aujourd'hui, heure de Tananarive, et cite les deux dates.
2. Le formulaire ne demande plus la date : il montre celle du jour.
3. Avant d'ouvrir, l'écran prévient que les articles ne se vendent plus jusqu'à la clôture ou l'annulation.

## Hors périmètre

- Programmer un inventaire à l'avance.
- Les sessions déjà ouvertes avec une date future : à clôturer ou à annuler depuis « Inventaire ».
