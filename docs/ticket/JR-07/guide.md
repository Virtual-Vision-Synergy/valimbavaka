# Guide d'intégration — JR-07 · Clôture : compter le stock reçu en boutique

Statut : écrit le 24/12/2026, tests automatiques à lancer en CI · [description](description.md) · [scénario](scenario-test.md)

## Contrat

- `ClosingLineRDto` a un champ de plus, `received`, après `opening`. Il peut être négatif : un inventaire a baissé
  le stock.
- Théorique = report + **reçu** + transféré + retour − vendu − livré − salon − shooting (`ClosingTally.theoretical`,
  et la fonction `theoretical` de `day-models.ts` pour l'écran).
- `gap` (stock du système − théorique) vaut désormais zéro : chaque type de mouvement a sa composante. Un nouveau type
  de mouvement doit être rangé dans `ClosingTally.add`.

## Points d'attention

- Une journée déjà verrouillée garde son comptage, son théorique figé et ses motifs dans les exports. L'écran, lui,
  relit le registre : une ancienne ligne reçue en boutique s'y affiche sans écart.
- Tableau de bord : une réception en boutique ne crée plus d'écart de stock ; seul le comptage du soir en crée un.
- Une journée oubliée se clôture avec la nouvelle règle.
- Aucune migration, aucun droit modifié.
