# SYS-19 · Contrôle des PR rouge à tort

> Ticket GitHub [#362](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/362) · Demandé par And-Matia le 28/12/2026

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## Le problème

Le contrôle « PR, commits et migrations » échoue sur chaque PR à cause du pied que la plateforme ajoute seule à la fin du
texte. Un contrôle toujours rouge cache les vraies erreurs.

## Critères d'acceptation

1. Ce pied exact, tout à la fin du corps, est ignoré.
2. Toute autre mention interdite, dans le titre, le corps ou un commit, bloque toujours la PR.
