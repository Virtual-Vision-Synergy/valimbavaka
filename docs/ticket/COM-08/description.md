# COM-08 · Commissions à récupérer après une annulation

> Ticket GitHub [#371](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/371) · Demandé par And-Matia le 28/12/2026 · Version visée : v1.9.6

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant qu'administrateur, je veux voir les commissions validées dont la vente a été annulée ensuite, afin de récupérer
ce qui a été versé en trop.

## Le problème

Une commission validée est prête à être versée. Quand sa vente est annulée, elle sortait de tous les chiffres. Seul le
journal le disait.

## Critères d'acceptation

1. « Commissions calculées » montre, en haut, chaque commission validée puis annulée : opération, date, vendeuse,
   montant ; et le total.
2. La liste ne dépend pas du mois choisi : une commission de novembre annulée en décembre y est.
3. Une commission annulée sans avoir été validée n'y est pas, ni une commission de 0 Ar.
4. L'administrateur la déclare réglée, après confirmation : elle quitte la liste et le journal le dit.
5. Rien à récupérer : rien ne s'affiche.
6. Vendeuse et livreur n'y ont pas accès.

## Choix

- L'application signale, l'administrateur décide : aucun montant n'est retenu sur un prochain versement.
- L'application ne sait pas si une commission validée a été versée. « Réglée » couvre donc les deux cas : argent
  récupéré, ou jamais versé.

## Hors périmètre

- Enregistrer les versements de commissions.

## Dépend de

- [COM-03](../COM-03/description.md), [FAC-04](../FAC-04/description.md)
