# DSH-05 · Tableau de bord sur une période

> Ticket GitHub [#289](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/289) · Demandé par And-Matia le 24/12/2026

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant qu'administrateur, je veux lire le tableau de bord du JJ/MM/AAAA au JJ/MM/AAAA, afin de suivre la boutique sur
les jours de mon choix et pas seulement aujourd'hui.

## Critères d'acceptation

1. L'administrateur choisit deux dates JJ/MM/AAAA, ou un raccourci : aujourd'hui, hier, 7 derniers jours, ce mois, mois
   dernier.
2. Chiffre d'affaires, dépenses, net, nombre de ventes et panier moyen suivent la période et se comparent à autant de
   jours juste avant.
3. La courbe, la répartition par gamme et par canal, les meilleurs articles et les vendeuses suivent la même période.
4. La période est dans l'adresse : un rechargement ou un lien rouvre les mêmes dates.
5. Une période incomplète, à l'envers ou de plus de 366 jours est refusée, avec la raison.
6. La vue d'ensemble reste le cockpit du jour, inchangée.

## Choix par défaut, à confirmer par le client

- L'onglet « Analyse détaillée » devient « Analyse par période » et s'ouvre sur les 7 derniers jours.
- Les alertes de stock et l'activité récente quittent cet onglet : elles parlent d'aujourd'hui, et restent dans la vue
  d'ensemble avec leur lien vers la page complète.
- L'objectif mensuel d'une vendeuse ne s'affiche que si la période est un mois entier ou le mois en cours jusqu'à
  aujourd'hui.

## Hors périmètre

- Export de l'analyse : les rapports (RPT-06) le font déjà par jour, mois ou année.
- Comparaison avec la même période de l'année d'avant.

## Dépend de

- [DSH-01](../DSH-01/description.md), [DSH-02](../DSH-02/description.md), [DSH-04](../DSH-04/description.md)
- [RPT-01](../RPT-01/description.md), [RPT-03](../RPT-03/description.md), [VTE-08](../VTE-08/description.md),
  [DEP-01](../DEP-01/description.md)
