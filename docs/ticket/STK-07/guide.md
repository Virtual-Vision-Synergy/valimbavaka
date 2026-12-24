# Guide d'intégration — STK-07 · Corriger une réception, un inventaire ou un lot

Statut : écrit le 24/12/2026, tests automatiques à lancer en CI · [description](description.md) · [scénario](scenario-test.md)

## En bref

Une correction ajoute un mouvement pour la différence. Aucun mouvement passé n'est modifié.

## Contrat exposé

| Élément | Où | Remarque |
|---|---|---|
| Corriger une ligne | `POST /api/v1/stocks/receipts/{id}/corrections` (`SupplierReceiptCorrectionWDto`) | `stocks.reverse` ; `locationId` vide = emplacement de la réception |
| `SupplierReceiptRDto.shortages` | lecture d'une réception | articles du bon reçus en moins ; vide si la réception est annulée |
| `SupplierReceiptLineRDto.articleCost` | lecture d'une réception | coût actuel de la fiche, vide sans droit sur les coûts |
| Coût d'achat seul | `PATCH /api/v1/articles/{id}/cost` (`ArticleCostWDto`) | `articles.update` |
| Annuler un lot | `POST /api/v1/production/batches/{id}/cancellation` | nouvelle permission `production.cancel`, administrateur |
| `ProductionBatchStatus.CANCELLED` | lots | à l'écran : `LotStatus` `CANCELLED` |
| `StockMovementService.lock` | feature `stock` | à appeler avant plusieurs groupes de mouvements dans une même transaction |
| `ArticleRDto.requireValidQuantity` | feature `article` | 422 pour une fraction de pièce |
| `ArticleStockCheck` | port de `article`, réalisé par `stock` | évite un cycle entre les deux features |

## Où regarder

- Correction : `valimbavaka-core/src/main/java/org/vvs/valimbavaka/feature/stock/service/impl/SupplierReceiptCorrectionServiceImpl.java:48`.
- Écart d'inventaire : `valimbavaka-core/src/main/java/org/vvs/valimbavaka/feature/inventory/service/impl/InventoryClosingServiceImpl.java:135`.
- Annulation d'un lot : `valimbavaka-core/src/main/java/org/vvs/valimbavaka/feature/production/service/impl/ProductionCompletion.java:57`.
- Ouverture de la journée : `valimbavaka-core/src/main/java/org/vvs/valimbavaka/feature/day/service/impl/BusinessDayServiceImpl.java:88`.
- Écrans : `receipt-correction`, `article-cost-offer`, `recent-receipts`, `production-lot-page`.

## Migration `2026_12_24-40`

- Un bon peut être reçu de nouveau quand sa réception est annulée (index unique limité aux réceptions validées).
- Une ligne de réception peut valoir 0 (article reçu par erreur). Statut `CANCELLED` pour les lots.
- Le retour en arrière échoue s'il existe déjà une ligne à 0, un lot annulé ou deux réceptions pour un même bon.

## Points d'attention

- **Règle changée depuis INV-04** : le stock final d'un inventaire vaut le compté plus les mouvements faits depuis.
- **Avec la clôture du soir (JR-08)** : un article corrigé le soir après son comptage n'est pas corrigé une seconde fois.
  Si le comptage du soir est égal au stock du système, il ne laisse aucun mouvement : l'écart de l'inventaire s'applique.
- **Différence répartie sur deux emplacements** : faire une correction par emplacement.
- **Bon livré en partie** : il reste clos ; l'article revient dans les alertes s'il est sous son seuil.
- **Anciennes annulations** : les bons dont la réception a été annulée avant cette version restent « reçus ».
- **Jour de la correction** : une correction ou une annulation compte dans la journée où elle est faite.
- **Lot annulé** : il sort des indicateurs du mois ; ses coûts restent lisibles sur sa fiche.
- **Écran des réceptions** : seules les 10 dernières sont listées, donc corrigeables depuis l'application.
