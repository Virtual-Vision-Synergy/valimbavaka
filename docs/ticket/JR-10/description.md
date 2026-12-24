# JR-10 · Journée clôturée intouchable, demi-pièces et messages lisibles

> Ticket GitHub [#308](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/308) · Demandé par And-Matia le 24/12/2026

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant qu'administrateur, je veux qu'une clôture signée ne change plus et que les messages se lisent sans effort, afin
de pouvoir me fier au papier du soir et au journal.

## Critères d'acceptation

1. Après la clôture, aucun geste choisi ne bouge le stock compté d'un point de vente : refus 409 qui dit quoi faire.
2. Un geste subi après la clôture (retour, échec de livraison) reste possible, sans changer la clôture signée.
3. Un article à la pièce refuse une fraction en prestation, en recette et en shooting (422).
4. Montants et quantités au format français dans les messages et au journal : « 17 000 Ar », « 1,965 ».
5. Une modification d'utilisateur dit ce qui change ; sans changement, rien au journal. Un email entouré d'espaces passe.
6. Une livraison dont la vente est annulée ou a un avoir affiche « Vente annulée », plus « Encaissée ».
7. La carte du livreur nomme les articles : « 2 × Savon noir ».

## Règle par opération, une fois la journée du jour clôturée

Point de vente = tout emplacement sauf l'entrepôt (Boutique, Livraison, Salon).

| Opération | Règle | Pourquoi |
|---|---|---|
| Vente, annulation, avoir, livraison remise et son annulation | 409, déjà en place | change la caisse signée |
| Prestation et son annulation, dépense et son annulation | 409, déjà en place | change la caisse signée |
| Transfert manuel, retour à l'entrepôt | 409 si un point de vente est concerné | geste choisi, il attend demain |
| Sortie shooting | 409 depuis un point de vente, permise depuis l'entrepôt | geste choisi |
| Retour de shooting | permis | la marchandise revient quand elle revient |
| Échec de livraison et son annulation | permis | constaté après la fermeture |
| Commande à livrer modifiée ou annulée, marchandise rendue | permis | retour physique |
| Réception fournisseur, sa correction, son annulation | 409 dans un point de vente, permise à l'entrepôt | livraison du soir possible à l'entrepôt |
| Production | permise | entrepôt seulement |
| Clôture d'un inventaire | permise | il doit pouvoir se terminer |

- Tout ce qui est permis compte pour l'ouverture du lendemain : la clôture se lit telle qu'elle était au verrouillage.
- Une journée pas encore ouverte ne bloque rien, comme avant.

## Dépend de

- [JR-06](../JR-06/description.md), [JR-08](../JR-08/description.md), [STK-07](../STK-07/description.md),
  [LIV-09](../LIV-09/description.md)
