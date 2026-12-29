# Scénario de test — LIV-10 · Tournée : arrêt au choix et compteurs justes

Statut : tests automatiques passés en CI le 28/12/2026 (PR #370) · Vérifié à la main le 28/12/2026 · [description](description.md) · [guide](guide.md)

## Cas

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Choisir le 4e arrêt | 4 arrêts, « Faire maintenant » sur le dernier | il passe en tête, les autres gardent leur ordre | `driver-round-order.spec.ts` « laisse le livreur faire un autre arrêt avant le premier » | ✅ | ✅ main |
| 2 | Livrer l'arrêt choisi | payé en espèces | enregistré, la tournée reprend au premier | `driver-round-order.spec.ts` « enregistre l’arrêt choisi, puis reprend l’ordre de la tournée » | ✅ | ✅ main |
| 3 | Avoir après la livraison | 2 livraisons de 32 000 Ar, un avoir | « Encaissé » 32 k, comme l'attendu de la clôture | `driver-round-order.spec.ts` « retire de « Encaissé » et de l’argent à rapporter une vente annulée depuis » | ✅ | ✅ main |
| 4 | Total de la page Livraisons | même avoir | le total encaissé l'exclut | `delivery-mapping.spec.ts` « ne compte comme encaissée qu’une livraison dont la vente tient toujours (LIV-10) » | ✅ | ✅ main |
| 5 | Historique | livraison avec avoir, moins de 5 minutes | « Vente annulée », pas de bouton « Annuler » | `driver-history-page.spec.ts` « dit « Vente annulée » quand un avoir est passé après la livraison (LIV-10) » | ✅ | — |
| 6 | Commande d'hier encore à livrer | 1 retard et 3 du jour | 0 sur 4, puis 2 sur 4 après sa livraison et une autre | `DeliveryDriverRoundIT.getChecklist_ordersOfYesterday_countsTheUnfinishedAndThoseFinishedToday` | ✅ | ✅ main |
| 7 | Commande d'hier terminée avant-hier | échec ancien | pas comptée aujourd'hui | `DeliveryDriverRoundIT.getChecklist_ordersOfYesterday_countsTheUnfinishedAndThoseFinishedToday` | ✅ | — |
| 8 | Jour sans commande | — | zéro partout | `DeliveryDayServiceImplTest.countByStatus_noOrderToday_returnsZeroForEveryStatus` | ✅ | ✅ main |
| 9 | Stock absent à la livraison | 0 disponible | 409, l'arrêt revient à faire | `driver-round-page.spec.ts` « annonce un « Livrée » refusé par le serveur et relit la tournée » | ✅ | ✅ main |
| 10 | Droits | sans jeton, autre livreur | 401, seulement ses arrêts | `DeliveryDriverRoundIT.getRound_withoutToken_returns401`, `DeliveryDriverRoundIT.getRound_driverAskingForAnotherDriver_onlySeesHisOwn` | ✅ | — |
| 11 | Téléphone | 390 px | rien ne dépasse | — | — | ✅ main |

## Résultat de l'exécution

- À la main, le 28/12/2026 : application réelle et PostgreSQL 16, livreur à 390 px, administrateur à 1 366 px.
- Tests automatiques : passés en CI le 28/12/2026 (PR #370).
