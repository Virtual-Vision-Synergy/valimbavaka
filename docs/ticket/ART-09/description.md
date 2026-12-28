# ART-09 · Archiver un article qu'on ne vend plus

> Ticket GitHub [#358](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/358) · Demandé par And-Matia le 28/12/2026 · Lot 2 de la revue du 26/12/2026

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant qu'administrateur, je veux archiver un article qu'on ne vend plus, afin que la caisse et le stock ne montrent
que ce qui se vend, sans perdre l'historique.

## Le problème

Le serveur sait désactiver un article depuis ART-01, mais aucun écran ne le propose : un ancien article reste partout.

## Critères d'acceptation

1. La fiche article propose « Archiver », ou « Réactiver » si l'article est archivé, à l'administrateur seul.
2. Une confirmation dit ce qui change. S'il reste du stock, elle donne la quantité et conseille de la sortir d'abord.
3. Un article archivé n'est plus dans la caisse ni dans la page Stocks, et le serveur refuse de le vendre.
4. Ses ventes, ses factures et ses mouvements sont gardés.
5. La liste des articles et son export ne montrent que les actifs ; un filtre retrouve les archivés.

## Hors périmètre

- Supprimer un article.
- Archiver plusieurs articles en une fois.
- Sortir le stock restant automatiquement.
