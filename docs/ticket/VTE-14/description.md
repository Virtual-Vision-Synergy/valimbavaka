# VTE-14 · Remise spéciale à la caisse, réservée à l'administrateur

> Ticket GitHub [#317](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/317) · Demandé par And-Matia le 24/12/2026 · Version visée : v1.6.0

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant qu'administrateur, je veux baisser le net d'un ticket à la caisse, afin d'accorder un prix à un client sans créer
une promotion.

## Critères d'acceptation

1. L'administrateur saisit un pourcentage ou un montant en ariary et voit le net obtenu avant d'appliquer.
2. La remise s'ajoute à la promotion et aux articles offerts, sur ce qui reste à payer.
3. Une remise nulle, négative, ou qui ne laisse rien à payer est refusée (422).
4. Une vendeuse ne voit pas l'option, et le serveur la lui refuse (403).
5. Le détail de la vente et le journal montrent la remise spéciale à part ; le reçu la compte dans « Remise ».

## Choix par défaut, à confirmer par le client

- Ni motif ni plafond : l'administrateur décide, le journal garde le montant et le compte qui a vendu.
- Pour ne rien faire payer, on offre l'article ([VTE-10](../VTE-10/description.md)) : la quantité donnée reste visible.
- La commission de la vendeuse est calculée sur le net payé, remise déduite.

## Hors périmètre

- Remise sur une seule ligne ; remise spéciale sur une commande à livrer ; total des remises spéciales sur une période.

## Dépend de

- [VTE-02](../VTE-02/description.md), [VTE-06](../VTE-06/description.md), [VTE-10](../VTE-10/description.md),
  [PRO-02](../PRO-02/description.md)
