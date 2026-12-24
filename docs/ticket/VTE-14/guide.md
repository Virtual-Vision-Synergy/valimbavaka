# Guide d'intégration — VTE-14 · Remise spéciale à la caisse, réservée à l'administrateur

Statut : écrit le 24/12/2026, tests automatiques à lancer en CI · [description](description.md) · [scénario](scenario-test.md)

## En bref

La vente reçoit un montant en ariary accordé à la main. Il est ajouté à la remise de la vente et gardé à part. Rien ne
change pour une vente sans remise spéciale.

## Contrat exposé

| Élément | Où | Remarque |
|---|---|---|
| `SaleWDto.specialDiscount` | `POST /api/v1/sales` | facultatif, en ariary ; 403 sans `sales.offer`, 422 si ≤ 0 ou ≥ au net à payer |
| `SaleRDto.specialDiscountAmount`, `SaleDetailRDto.specialDiscountAmount` | lecture d'une vente | déjà comprise dans `discountAmount` ; 0 sans remise |

- Droit : `sales.offer`, le même que « produit offert ». Donner l'un donne l'autre.
- Données : `sales.special_discount_amount` (0 pour les ventes passées), migration `2026_12_24-90`.
- Calcul : `SaleDiscount.plusSpecial` (serveur), `PosCart.specialAmount` et `specialAmount` de `pos-pricing.ts` (caisse).
- Écran : `PosSpecial`, affiché dans le ticket quand l'utilisateur peut offrir.

## Points d'attention

- **Pourcentage** : la caisse le convertit en ariary entiers et envoie le montant ; il suit le ticket tant que la vente
  n'est pas encaissée.
- **Répartition** : la remise est partagée selon ce que chaque ligne coûte encore ; une ligne offerte n'en reçoit rien.
- **Ticket en attente** : la remise est gardée avec le ticket ; repris par quelqu'un sans le droit, elle disparaît.
- **Remise devenue trop grande** (article retiré) : elle est sans effet et l'écran le dit, au lieu de donner un net nul.
