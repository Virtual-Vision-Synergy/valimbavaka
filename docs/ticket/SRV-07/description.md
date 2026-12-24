# SRV-07 · Une coupure Internet ne fait plus échouer une mise à jour

> Ticket GitHub [#320](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/320) · Constaté le 24/12/2026 · Version visée : v1.7.0

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant qu'administrateur, je veux que la mise à jour reprenne après une coupure Internet, afin de ne pas devoir la
relancer à la main.

## Constat

À l'installation de la v1.6.0, la connexion a coupé au bout de 5 minutes de téléchargement et le déploiement s'est
arrêté. L'application n'avait pas été touchée ; un deuxième essai, lancé à la main, a réussi en 1 minute.

## Critères d'acceptation

1. Un téléchargement coupé est repris, 5 essais au plus, sans arrêter l'application.
2. Après 5 échecs, rien n'est remplacé et le message le dit.
3. Une connexion lente a le temps de finir : 45 minutes au lieu de 20.

## Dépend de

- [SRV-06](../SRV-06/description.md)
