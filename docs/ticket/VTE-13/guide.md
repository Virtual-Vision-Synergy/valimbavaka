# Guide d'intégration — VTE-13 · Détail des paiements dans les ventes

Statut : écrit le 24/12/2026, tests automatiques à lancer en CI · [description](description.md) · [scénario](scenario-test.md)

## En bref

`GET /api/v1/days/payments` donne l'argent d'un jour par moyen de paiement. `GET /api/v1/sales` accepte un moyen en
filtre. Pas de migration.

## Contrat exposé

| Élément | Où | Remarque |
|---|---|---|
| `DayPaymentsRDto` | `GET /api/v1/days/payments` | `sales.read` ; `date` (aujourd'hui par défaut), `salesChannelId`, `sellerId` |
| `DayPaymentRDto` | idem | seulement les moyens utilisés ; `net` = `sold` + `services` − `refunded` |
| `cashHidden` | idem | vrai : les montants de `CASH` et `ON_DELIVERY` sont `null`, le nombre de ventes reste |
| `paymentMethod` | `GET /api/v1/sales` | facultatif ; garde aussi les paiements partagés ; valeur inconnue : 400 |
| `SalePaymentService.getMethodSummary` | feature `sale` | mêmes règles que `getPaymentTotals`, avec les filtres |
| `PaymentLabel` | `features/sales/components/payment-label` | `detailed` : montants ; `stacked` : un moyen par ligne |
| `DayPayments` | `features/sales/components/day-payments` | totaux et choix du moyen (`value`) |

`DayPaymentsServiceImpl` est dans `dayoverview`, qui a déjà le droit de lire les ventes, le salon et la journée.

## Accord avec la clôture

- Espèces + à la livraison = espèces attendues, **avant** le fond de caisse et les dépenses payées en espèces.
- MVola + Orange Money + carte = « autres moyens » de la clôture.
- Une vente annulée le jour même ne compte pas. Un avoir sur une vente d'un autre jour est retiré le jour de l'avoir.
- Les prestations n'ont ni canal ni vendeuse de vente : elles ne sont ajoutées que sans filtre.

## Points d'attention

- **Ordre de fusion** : sans la permission créée par JR-09, personne ne voit les espèces du jour ouvert, pas même
  l'administrateur.
- **Portée du masquage** : le total des espèces n'est pas donné, ni la somme de tous les moyens. Le montant des ventes,
  le total des articles vendus et la caisse de clôture restent lisibles par ailleurs : qui veut calculer le peut.
- **Paiement partagé** : la vente compte une fois pour chacun de ses moyens ; la somme des nombres peut dépasser le
  nombre de ventes.
- **Filtre et ventes annulées** : la liste filtrée les montre avec leur badge, comme la liste complète ; les totaux non.
- **Changer de jour** remet « Tous les paiements ».
