# JR-11 · Clôture : tout afficher aux vendeuses, motifs limités

> Ticket GitHub [#323](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/323) · Décidé par And-Matia le 24/12/2026 · Version visée : v1.7.0

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant que vendeuse, je veux voir à la clôture ce qui est attendu, comme avant, afin de compter une seule fois ; en tant
qu'administrateur, je veux qu'un article manquant soit déclaré cassé, volé ou perdu, jamais « Erreur de saisie ».

## Critères d'acceptation

1. Une vendeuse voit les mouvements du jour, la quantité attendue, l'écart, les espèces attendues et le net, comme
   l'administrateur.
2. Le champ « Compté » part de la quantité attendue : on corrige ce qui diffère, puis on enregistre une fois.
3. S'il manque un article, une vendeuse ne peut choisir que « Casse » ou « Vol ou perte » ; écrire une note est inutile.
4. S'il y a un article en trop, elle choisit « Autre » et dit pourquoi ; l'administrateur approuve.
5. L'écart de caisse peut être expliqué, ce n'est plus obligatoire.
6. « Ventes & factures » montre les espèces, le total et le net du jour à la vendeuse, même journée ouverte.

## Règles

- Le serveur refuse (422) un autre motif, même envoyé sans passer par l'écran.
- Une vente, un transfert ou une dépense après le comptage le rend toujours périmé : le champ se vide, il faut recompter.
- L'administrateur garde les cinq motifs et la page « Écarts à vérifier ».

## Remplace

- Les critères 1 à 3 de [JR-09](../JR-09/description.md) (comptage à l'aveugle, recomptage, note obligatoire).
- Les espèces masquées de VTE-13 et VTE-14.
