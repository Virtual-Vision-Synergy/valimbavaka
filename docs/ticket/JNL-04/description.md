# JNL-04 · Journal à l'heure de Madagascar

> Ticket GitHub [#285](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/285) · Demandé par And-Matia le 24/12/2026 · Version visée : v1.5.0

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant qu'administrateur, je veux lire le journal à l'heure de la boutique, afin de retracer une journée sans
convertir les heures.

## Critères d'acceptation

1. Les heures du journal sont celles de Madagascar (UTC+3), quel que soit le fuseau du poste.
2. Le jour choisi va de 00:00 à 23:59 à Madagascar ; la page s'ouvre sur le jour de la boutique.
3. Les nouvelles lignes écrivent « tournée du JJ/MM/AAAA » et « retour prévu le JJ/MM/AAAA HH:MM ».

## Hors périmètre

- Les instants enregistrés ne changent pas : aucune migration. Les textes déjà écrits au journal restent tels quels.

## Dépend de

- [JNL-03](../JNL-03/description.md), dont la règle du jour UTC est remplacée
