# Scénario de test — LIV-09 · Livraison : paiement réel, modification et annulation

Statut : tests automatiques écrits, ☐ à lancer en CI · Vérifié à la main le 24/12/2026 · [description](description.md) · [guide](guide.md)

## Pré-requis

- Migration `2026_12_24-30-changelog.sql` ; journée ouverte ; un administrateur, une vendeuse, deux livreurs.
- Statuts : ☐ = test automatique non exécuté ; ✅ main = passé à la main sur l'application (voir « Résultat »).

## Paiement à la livraison

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Espèces, MVola, Orange Money | savon à 10 000 | vente `ON_DELIVERY`, `MVOLA`, `ORANGE_MONEY` | `DeliveryCompletionIT.markDelivered_paymentToldByTheDriver_isTheMethodOfTheSale`, `DeliverySaleTest.record_paymentToldByTheDriver_setsTheMethodOfTheSale` | ☐ | ✅ main |
| 1b | Caisse de clôture | 3 en espèces, 2 en mobile money | 30 000 attendus, 20 000 autres moyens | — (à la main) | ☐ | ✅ main |
| 1c | Journal | MVola | « … Ar à la livraison (MVola) » | `DeliveryCompletionServiceImplTest.markDelivered_paidByMobileMoney_keepsTheMethodOnTheOrderAndInTheJournal` | ☐ | ✅ main |
| 1d | Moyen inconnu | `CARD` | 400, rien de changé | `DeliveryCompletionIT.markDelivered_unknownPaymentMethod_returns400` | ☐ | ✅ main |
| 1e | Choix du livreur | « Livré et encaissé » | feuille à trois boutons ; retour = rien envoyé | `driver-round-payment.spec.ts` « ne marque rien tant que… » | ☐ | ✅ main |
| 1f | Fin de tournée | espèces 25 500, MVola 25 500 | les deux montants séparés | `driver-round-payment.spec.ts` « sépare en fin de tournée… » | ☐ | — |
| 2 | Ancienne application | aucun corps, ou `{}` | 200, vente `ON_DELIVERY` | `DeliveryCompletionIT` (tests LIV-03) | ☐ | ✅ main |
| 2b | Hors ligne | Orange Money sans réseau | gardé, envoyé au retour du réseau | `delivery-queue.spec.ts`, `delivery-service.spec.ts` « envoie la façon de payer… » | ☐ | ✅ main |
| 2c | Même saisie rejouée | même `Idempotency-Key` | une seule vente | `DeliveryCompletionIT` (tests LIV-03) | ☐ | ✅ main |
| 2d | Annuler l'action | MVola, moins de 5 min | paiement effacé, « à préparer » | `DeliveryOrderTest.undo_deliveredOrder_forgetsHowTheCustomerPaid` | ☐ | ✅ main |

## Modification et annulation

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 3 | Autre livreur et autre jour | demain, tournée qui a 1 arrêt | arrêt 2, montant inchangé | `DeliveryChangeIT.updateOrder_administrator_movesTheOrderToTheEndOfTheOtherRound` | ☐ | ✅ main |
| 3b | Adresse seule | « Lot 3 » | même arrêt | `DeliveryChangeServiceImplTest.updateOrder_addressOnly_keepsItsPositionInTheRound` | ☐ | ✅ main |
| 3c | Rien de changé | mêmes valeurs | aucune ligne de journal | `DeliveryChangeServiceImplTest.updateOrder_nothingChanged_writesNoJournalLine` | ☐ | — |
| 3d | Champs interdits | `status`, `amount` | ignorés | `DeliveryChangeIT.updateOrder_forbiddenFieldsInTheBody_areIgnored` | ☐ | ✅ main |
| 3e | Jour passé, livreur ou champ invalide | hier ; une vendeuse ; adresse vide | 422 | `DeliveryChangeIT.updateOrder_dayInThePast_returns422`, `DeliveryOrderPolicyTest.checkChange_newDriverInactive_throwsBusinessException` | ☐ | ✅ main |
| 3f | Modifiée par un autre poste | `version` dépassée | 409 | `DeliveryChangeServiceImplTest.updateOrder_readBeforeAnotherChange_throwsConflict` | ☐ | ✅ main |
| 3g | Commande annulée ou livrée | modifier | 409 | `DeliveryChangeIT.updateOrder_cancelledOrder_returns409`, `DeliveryChangeServiceImplTest.updateOrder_deliveredOrder_throwsConflict` | ☐ | ✅ main |
| 3h | En retard, jour gardé | prévue hier | acceptée | `DeliveryOrderPolicyTest.checkChange_lateOrderKeepingItsDayAndDriver_isAcceptedAndStripped` | ☐ | — |
| 3i | Écran | bouton « Modifier » | boîte remplie, refus affiché dedans | `deliveries-page.spec.ts` « modifie l'adresse et le téléphone… » | ☐ | ✅ main |
| 4 | Annuler, articles au magasin | « Le client a renoncé » | stock inchangé, motif gardé | `DeliveryChangeIT.cancelOrder_goodsNotLeft_keepsTheStockAndTracesTheReason` | ☐ | ✅ main |
| 4b | Annuler, articles déjà transférés | 2 savons | 2 de moins à Livraison, 2 de plus à l'entrepôt | `DeliveryChangeIT.cancelOrder_goodsAlreadyMoved_returnsThemToTheWarehouse` | ☐ | ✅ main |
| 4c | Sans motif | espaces | 422 | `DeliveryChangeIT.cancelOrder_blankReason_returns422`, `deliveries-page.spec.ts` « annule la commande avec son motif… » | ☐ | ✅ main |
| 4d | Annuler deux fois ; inconnue |  | 409 ; 404 | `DeliveryChangeServiceImplTest.cancelOrder_alreadyCancelled_throwsConflictAndMovesNoStock`, `DeliveryChangeIT.cancelOrder_unknownOrder_returns404` | ☐ | ✅ main |
| 4e | Livrer et annuler en même temps | 8 essais | une seule action passe, une vente au plus | — (à la main) | ☐ | ✅ main |
| 4f | Vendeuse, livreur, sans jeton | modifier, annuler | 403, 403, 401 ; pas de bouton | `DeliveryChangeIT.updateOrder_sellerOrNoToken_isRefused`, `cancelOrder_driverOrSeller_returns403`, `deliveries-page.spec.ts` | ☐ | ✅ main |
| 5 | Journal | livreur, jour, adresse, téléphone | noms et dates ; ni adresse ni numéro | `DeliveryChangeServiceImplTest.updateOrder_otherDriverAndDay_joinsTheEndOfTheNewRoundAndTracesItWithoutCustomerData` | ☐ | ✅ main |

## Retards et échecs avant départ

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 6 | Commande d'hier | non faite ; finie aujourd'hui ; finie avant ; annulée | les deux premières seulement | `DeliveryDriverRoundIT.getRound_ordersOfYesterday_keepsTheUnfinishedAndThoseFinishedToday` | ☐ | ✅ main (sauf annulée) |
| 6b | Affichage | prévue le 23/12/2026 | en tête, « En retard · prévue le 23/12/2026 » | `driver-round-payment.spec.ts` « met en tête… », `delivery-mapping.spec.ts` | ☐ | ✅ main |
| 6c | Un autre livreur | `driverId` d'un autre | seulement ses commandes | `DeliveryDriverRoundIT.getRound_driverAskingForAnotherDriver_onlySeesHisOwn` | ☐ | — |
| 6d | Sans jeton |  | 401 | `DeliveryDriverRoundIT.getRound_withoutToken_returns401` | ☐ | ✅ main |
| 7 | Échec, rien à Livraison | 2 crèmes | 200, aucun mouvement | `DeliveryFailureIT.reportFailure_articlesNeverLeft_failsTheOrderWithoutAnyStockMovement` | ☐ | ✅ main |
| 7b | Une partie à Livraison | 3 huiles prévues, 2 présentes | 2 rendues, écrit au journal | `DeliveryReturnTest.record_deliveryHoldsOnlyAPart_returnsWhatIsThere` | ☐ | ✅ main |
| 7c | Case « pas partis » cochée | 2 huiles d'une autre commande | elles restent à Livraison | `DeliveryFailureIT.reportFailure_driverSaysTheGoodsDidNotLeave_keepsTheArticlesOfTheOtherOrders` | ☐ | ✅ main |
| 7d | Annuler ces échecs | moins de 5 min | stock comme avant l'échec | `DeliveryReturnTest.undoReturn_nothingCameBack_movesNothing` | ☐ | ✅ main |

## Recette manuelle

| # | Étape | Attendu | Statut |
|---|---|---|---|
| R1 | Livreur : « Livré et encaissé », MVola | la vente porte MVola, la caisse du livreur ne monte pas | 🧪 |
| R2 | Livreur sans réseau : livrer en Orange Money, puis revenir en ligne | envoyé une seule fois | 🧪 |
| R3 | Administrateur : changer le livreur et le jour | la commande est dans l'autre tournée | 🧪 |
| R4 | Administrateur : annuler avec un motif | visible avec le filtre « Annulée », motif au détail | 🧪 |
| R5 | Le lendemain, une commande non faite | en tête de la tournée, « En retard » | 🧪 |
| R6 | Échec d'une commande restée au magasin | enregistré sans message de stock | 🧪 |

## Résultat de l'exécution

- 24/12/2026, à la main : application réelle et PostgreSQL 16 sur une base jetable neuve (toutes les migrations) ; 41
  contrôles sur l'API ; écrans du livreur (390 px) et de l'administrateur (1366 px et 390 px).
- Migration sur une base déjà remplie : **non essayée**.
- Tests automatiques : compilés, **non exécutés** ; à lancer en CI.

## Anomalies

- Aucune.
