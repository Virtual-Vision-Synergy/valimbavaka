# Guide d'intégration — VTE-10 · Produit offert, retour de stock réservé et net du jour

Statut : écrit le 23/12/2026, tests automatiques à lancer en CI · [description](description.md) · [scénario](scenario-test.md)

## En bref

Une ligne de vente porte la part offerte de sa quantité. Tout le stock sort ; la valeur offerte est ajoutée à la remise
de la vente. Rien ne change pour une vente sans cadeau.

## Contrat exposé

| Élément | Où | Remarque |
|---|---|---|
| `SaleLineWDto.offeredQuantity` | `POST /api/v1/sales` | facultatif, de 0 à la quantité ; 403 sans `sales.offer`, 422 hors bornes |
| `SaleLineRDto.offeredQuantity`, `SaleDetailLineRDto.offeredQuantity` | lecture d'une vente | 0 sans cadeau |
| `ClosingCashRDto.salesTotal`, `expensesTotal`, `netTotal` | `GET /api/v1/days/closing/cash` | tous moyens de paiement, toutes caisses |
| `RevenueKpiRDto.expenses`, `net` | `GET /api/v1/dashboard` | le CA (`amount`) ne change pas |

- Permission `sales.offer` : administrateur seul. `transfers.return` : retirée à la vendeuse.
- Données : `sale_lines.offered_quantity` (0 pour les ventes passées), migration `2026_12_23-40`.
- Droit qui dépend du contenu de la requête : `security/CurrentPermissions` ; l'accès à une URL reste `@HasPermission`.
- Calcul : `SaleDiscount.plusOffered` (serveur) et `PosCart` (caisse), sur la même règle.
- Net de la page Ventes : calculé à l'écran (`sold-articles`), car `sale` ne dépend pas de `expense` (ArchUnit).

## Points d'attention

- **Promotion** : elle porte sur la part payée seulement ; un ticket entièrement offert n'en garde aucune.
- **Commission** : calculée sur le net payé. Pour une règle à la marge, le coût des unités offertes est déduit.
- **Rapports** : la valeur des cadeaux est dans les remises, pas dans une colonne à part.
- **Reçu** : la mention est ajoutée au libellé figé de la facture (`InvoiceDrafts`), sans migration des factures.
- **Ticket en attente** : repris par quelqu'un sans `sales.offer`, le cadeau redevient payant.
- **Transfert vers l'entrepôt** : refusé sans `transfers.return` (`TransferPolicy`), sinon la vendeuse contournait la
  règle. Le retour d'une livraison en échec n'est pas concerné.
- **Clôture et page Ventes** peuvent différer quand une vente d'un autre jour est remboursée : la clôture retire l'argent
  rendu le jour même, la page Ventes compte les ventes de la date choisie.
