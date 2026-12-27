# JR-16 · Fichiers de clôture identiques à l'écran

> Ticket GitHub [#353](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/353) · Demandé par And-Matia le 27/12/2026 · Correctif 6 de la revue du 26/12/2026

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant qu'administrateur, je veux que le fichier de clôture dise la même chose que l'écran, afin de ne pas chercher
un écart qui n'existe pas.

## Le problème

| Dans le fichier | En réalité |
|---|---|
| Prestations du salon « hors caisse » | leur argent est dans les encaissements |
| Décaissé : -15 000 Ar | 15 000 Ar préparés puis remis en caisse |
| Écart de caisse sans explication | la vendeuse l'a écrite à l'écran |
| Motif « Autre » seul | l'explication existe à l'écran |
| À remettre : 29 000 Ar | le chef a déjà reçu cet argent |

## Critères d'acceptation

1. Les prestations sont annoncées « en plus des ventes, comprises dans les encaissements ».
2. L'argent remis en caisse a sa colonne ; « Décaissé » n'est plus négatif.
3. Fond du matin + encaissé - dépenses - décaissé + remis = espèces attendues, à lire sur la ligne.
4. L'explication d'un écart de caisse, et celle d'un écart de stock, figurent dans le fichier.
5. Un décaissement préparé est cité avec son numéro, son montant et son état.
6. Les montants s'écrivent comme à l'écran, avec deux décimales quand il y en a.

## Hors périmètre

- Les autres fichiers (ventes, dépenses, commissions).
