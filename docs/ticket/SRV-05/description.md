# SRV-05 · Prestations encaissées et retours de shooting partiels

> Ticket GitHub [#293](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/293) · Demandé par And-Matia le 24/12/2026 · Relecture complète de l'application

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant qu'administrateur, je veux que l'argent des prestations salon entre dans la caisse du soir, pouvoir annuler une
prestation saisie par erreur et dire ce qui est revenu, cassé ou perdu après un shooting, afin que la caisse et le stock
disent la vérité.

## Critères d'acceptation

1. Une prestation garde son moyen de paiement, espèces par défaut. Les anciennes restent « non saisi ».
2. À la clôture, les espèces des prestations entrent dans les espèces attendues de la boutique, le reste dans
   « MVola / Orange / Carte ».
3. Une prestation s'enregistre seulement si la journée est ouverte.
4. L'administrateur annule une prestation avec un motif : le stock salon revient, la commission est annulée, l'argent
   sort de la caisse attendue, le journal garde le motif. C'est refusé avec un message clair une fois la journée clôturée.
5. Une consommation au-dessus de la recette est acceptée, et signalée à l'administrateur.
6. L'administrateur rend une sortie shooting article par article : rendu, cassé, perdu. Le cassé et le perdu ne
   reviennent jamais au stock. Rien ne peut revenir au-delà de ce qui est sorti.
7. Un article compté à la pièce ne sort et ne revient qu'en nombre entier.

## Choix par défaut, à confirmer par le client

- L'argent des prestations est dans la caisse de la **boutique**, pas dans celle du salon.
- « Net du jour » reste ventes − dépenses : les prestations sont affichées à part, comme au tableau de bord.
- Une prestation s'annule en entier, le jour même ; un autre jour, il faut que sa journée soit encore ouverte.

## Hors périmètre

- Paiement d'une prestation en plusieurs moyens ; correction du moyen de paiement ; total des pertes de shooting.

## Dépend de

- [SRV-02](../SRV-02/description.md), [SRV-03](../SRV-03/description.md), [SRV-04](../SRV-04/description.md)
- [SHO-01](../SHO-01/description.md), [SHO-02](../SHO-02/description.md), [SHO-03](../SHO-03/description.md)
- [JR-06](../JR-06/description.md), [COM-02](../COM-02/description.md)
