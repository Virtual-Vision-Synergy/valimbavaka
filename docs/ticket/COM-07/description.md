# COM-07 · Total des ventes à côté des commissions

> Ticket GitHub [#319](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/319) · Demandé par And-Matia le 24/12/2026 · Version visée : v1.7.0

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant qu'administrateur, je veux voir le total vendu par chaque vendeuse à côté de sa commission, afin de vérifier et
d'expliquer le montant à payer.

## Critères d'acceptation

1. « Commissions par vendeuse » montre le total des ventes du mois affiché, pour chaque vendeuse.
2. Le suivi d'une vendeuse, et « Mes commissions » pour elle-même, montrent ce total avec les autres chiffres du mois.
3. Le total réunit les commissions à valider et validées ; une vente annulée n'y compte pas.
4. Les deux écrans restent lisibles avec un total à huit chiffres, sur PC et au téléphone.

## Choix

- Le total réunit les ventes et les prestations de la vendeuse : c'est le chiffre comparé à son objectif.
- Les exports Excel et PDF ont déjà la colonne « CA (Ar) » avec son total ([COM-05](../COM-05/description.md)).

## Hors périmètre

- Total de toutes les vendeuses réunies.

## Dépend de

- [COM-03](../COM-03/description.md), [COM-04](../COM-04/description.md)
