# COM-09 · Objectif unique et marge masquée aux vendeuses

> Ticket GitHub [#373](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/373) · Demandé par And-Matia le 29/12/2026 · Version visée : v2.0.0

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant qu'administrateur, je veux le même avancement que la vendeuse sur son objectif, et qu'elle ne puisse pas
retrouver mes coûts d'achat, afin de parler des mêmes chiffres sans dévoiler mes marges.

## Le problème

- Hanta a vendu 875 400 Ar et fait 70 000 Ar de prestations pour un objectif de 2 000 000 Ar. Le tableau de bord disait
  44 %, « Mes commissions » 47 %.
- Avec une règle de 12 % sur la marge, la vendeuse lisait « base 20 000 » pour un article vendu 35 000 : le coût est
  15 000.

## Critères d'acceptation

1. L'objectif compte les ventes et les prestations, au tableau de bord comme dans « Mes commissions ».
2. L'objectif de la boutique est la somme des lignes des vendeuses actives qui ont un objectif.
3. Le chiffre d'affaires et le nombre de ventes de chaque vendeuse restent affichés à côté.
4. Sur la marge, la vendeuse ne reçoit ni la base, ni le taux, ni la règle : suivi, relevé Excel et PDF, détail d'une
   vente.
5. Sur le chiffre d'affaires, rien ne change pour elle. L'administrateur voit toujours tout.

## Choix

- Ventes et prestations : c'est la règle déjà écrite dans [COM-07](../COM-07/description.md), et la vendeuse est
  commissionnée sur les deux.
- Le taux est masqué avec la base : commission divisée par taux redonne la marge.

## Limite

- Une vendeuse à qui l'on dit son taux sur la marge peut encore faire ce calcul. Une règle sur le chiffre d'affaires
  l'évite.

## Dépend de

- [COM-04](../COM-04/description.md), [COM-07](../COM-07/description.md), [DSH-05](../DSH-05/description.md)
