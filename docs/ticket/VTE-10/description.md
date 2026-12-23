# VTE-10 · Produit offert, retour de stock réservé et net du jour

> Ticket GitHub [#274](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/274) · Demandé par And-Matia le 23/12/2026 · Version visée : v1.4.0

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant qu'administrateur, je veux offrir un article à la caisse, garder pour moi le retour de stock et voir ce qu'il
reste des ventes une fois les dépenses payées, afin de savoir ce que la journée laisse vraiment.

## Critères d'acceptation

1. À la caisse, l'administrateur offre une partie ou la totalité d'une ligne : le stock sort en entier, seule la part
   payée est facturée.
2. Une vendeuse ne voit pas cette option, et le serveur la lui refuse (403).
3. Le reçu, le détail de la vente et le journal disent combien d'unités ont été offertes.
4. Le retour de stock est réservé à l'administrateur, y compris sous la forme d'un transfert manuel vers l'entrepôt.
5. Les dépenses internes du jour sont retirées des ventes du jour à la clôture (écran, PDF, Excel), au tableau de bord et
   sur la page Ventes.

## Choix par défaut, à confirmer par le client

- Le chiffre d'affaires garde sa définition : les dépenses sont affichées à côté, avec le net.
- « Retour de stock » = Boutique → Entrepôt. L'avoir d'un client était déjà réservé à l'administrateur.
- Offrir n'exige pas de motif et n'est pas plafonné.

## Hors périmètre

- Produit offert sur une commande à livrer ; total des cadeaux sur une période.

## Dépend de

- [VTE-01](../VTE-01/description.md), [VTE-02](../VTE-02/description.md), [VTE-06](../VTE-06/description.md)
- [PRO-02](../PRO-02/description.md), [TRF-03](../TRF-03/description.md), [DEP-01](../DEP-01/description.md),
  [JR-06](../JR-06/description.md), [DSH-01](../DSH-01/description.md)
