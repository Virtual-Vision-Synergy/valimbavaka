# Guide d'intégration — LIV-09 · Livraison : paiement réel, modification et annulation

Statut : écrit le 24/12/2026, tests automatiques à lancer en CI · [description](description.md) · [scénario](scenario-test.md)

## En bref

La commande garde la façon dont le client a payé et, si elle est annulée, son motif. Toutes les nouveautés de l'API sont
facultatives ou sur de nouvelles adresses : une ancienne application continue de fonctionner.

## Contrat exposé

| Élément | Où | Remarque |
|---|---|---|
| `DeliveryCompletionWDto.paymentMethod` | `POST /api/v1/deliveries/{id}/deliver` | corps facultatif ; `CASH`, `MVOLA`, `ORANGE_MONEY`, sinon 400 |
| `DeliveryFailureWDto.goodsLeft` | `POST /api/v1/deliveries/{id}/failure` | facultatif ; `false` = articles jamais partis, aucun mouvement |
| `DeliveryOrderUpdateWDto` | `PUT /api/v1/deliveries/{id}` | `deliveries.update` ; 409 si la commande n'est plus « à préparer » ou si `version` est dépassée |
| `DeliveryCancellationWDto` | `POST /api/v1/deliveries/{id}/cancel` | `deliveries.cancel` ; motif obligatoire (280), `goodsLeft` facultatif |
| Tournée avec retards | `GET /api/v1/deliveries/round?date=&driverId=` | `deliveries.read` ; un livreur ne voit que la sienne |
| `DeliveryOrderRDto.paymentMethod`, `cancellationReason` | lecture d'une commande | `null` si rien n'est dit |

- Permissions `deliveries.update` et `deliveries.cancel` : administrateur seul.
- Données : `delivery_orders.payment_method` et `cancellation_reason`, migration `2026_12_24-30`.
- Vente créée à la livraison : Espèces ou rien → `ON_DELIVERY` ; MVola et Orange Money → leur propre moyen
  (`DeliverySale`). La clôture n'a pas changé : `ClosingCashReader.toTotals` classait déjà ces moyens.
- Retour de stock : `DeliveryReturn.record` rend ce qui est réellement au stock Livraison, et dit s'il a tout rendu,
  une partie ou rien (`DeliveryGoodsReturn`).

## Points d'attention

- **Pas de réservation** : créer une commande ne retire ni ne réserve de stock. Il n'y a donc rien à libérer à
  l'annulation, sauf les articles déjà transférés à la main vers Livraison.
- **Stock Livraison commun** : un échec signalé sans cocher « Les articles ne sont pas partis » reprend les mêmes
  articles, même s'ils étaient prévus pour une autre commande.
- **Tournée du jour** : elle contient aussi les commandes d'un jour passé livrées ou en échec depuis minuit
  (Antananarivo), pour que l'argent encaissé reste compté.
- **`GET /api/v1/deliveries?date=`** n'a pas changé : il donne les commandes d'un jour précis.
- **Facture** : un paiement en espèces y reste écrit « À la livraison ».
- **Annuler l'action** (5 minutes, LIV-05) : efface aussi le paiement et ne reprend que ce qui était revenu en stock.
- **Journal** : le livreur, le jour et le mot « adresse » ou « téléphone » ; jamais leur valeur.
