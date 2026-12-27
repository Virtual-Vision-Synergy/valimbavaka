# VTE-17 · Net du jour toujours juste

> Ticket GitHub [#349](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/349) · Demandé par And-Matia le 27/12/2026 · Correctif 4 de la revue du 26/12/2026

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant que chef, je veux que le « Net du jour » retire toujours les dépenses, afin de ne pas croire qu'il reste plus
d'argent qu'en vrai.

## Le problème

Le 23/12, 55 000 Ar de ventes et 10 000 Ar de dépenses donnent un net de 45 000 Ar. En vidant la date, la page montre
les ventes du jour mais oublie leurs dépenses. Elle les oublie aussi, sans le dire, quand leur lecture échoue.

## Critères d'acceptation

1. Sur les ventes et les livraisons, un champ date vidé reprend la date affichée.
2. Tant que les dépenses ne sont pas lues, le net affiche « — ». Si la lecture échoue, la page le dit et propose
   « Réessayer ».
3. Pour les ventes d'un canal ou d'une vendeuse, le chiffre s'appelle « Net des ventes » : les dépenses n'y sont pas.
4. Un total des ventes qui n'a pas pu être lu ne laisse pas celui d'avant à l'écran.

## Hors périmètre

- La définition du net : ventes moins dépenses, prestations du salon à part (SRV-05).
- Clôture, rapports et prestations : vider la date y revient exprès à aujourd'hui.
- Les champs de période « Du » et « Au » : les vider a un sens ou affiche déjà un message.
