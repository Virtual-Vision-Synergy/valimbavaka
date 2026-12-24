# SYS-14 · Dates au format JJ/MM/AAAA partout

> Ticket GitHub [#279](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/279) · Demandé par And-Matia le 24/12/2026 · Version visée : v1.5.0

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant que vendeuse, je veux lire et taper toutes les dates en JJ/MM/AAAA, afin de ne pas confondre le jour et le mois.

## Critères d'acceptation

1. Un champ de date se lit et se tape en JJ/MM/AAAA, quelle que soit la langue du navigateur.
2. Les listes, titres, graphiques et notifications affichent la date en JJ/MM/AAAA, année comprise.
3. Une date impossible ou incomplète est signalée et n'est pas envoyée au serveur.

## Règles

- Le jour de la semaine reste écrit en lettres quand il aide : « mardi 10/11/2026 ».
- « Aujourd'hui » et « Hier » restent dans la liste des transferts.
- Un mois seul reste en lettres : « Décembre 2026 ».
- Les échanges avec le serveur restent au format ISO.

## Hors périmètre

- Heures du journal, affichées en UTC (JNL-03).
- PDF, Excel et messages du serveur : déjà en JJ/MM/AAAA.

## Dépend de

- [SYS-13](../SYS-13/description.md)
