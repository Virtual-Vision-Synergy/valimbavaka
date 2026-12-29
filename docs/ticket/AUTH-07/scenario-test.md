# Scénario de test — AUTH-07 · Sessions, renvois hors ligne et suivi des livraisons

Statut : tests automatiques passés en CI le 29/12/2026 (PR #385) · Vérifié à la main le 29/12/2026 · [description](description.md) · [guide](guide.md)

## Pré-requis

- Deux navigateurs sur le même compte ; une commande prévue la veille, encore à préparer.
- Statuts : ☐ = test automatique non exécuté ; ✅ main = passé à la main sur l'application (voir « Résultat »).

## Cas

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Compte désactivé puis réactivé | ancienne session | 401, il faut se reconnecter | `UserStatusIT.setActive_deactivatedThenReactivated_doesNotReviveTheOldSession` | ✅ | ✅ main |
| 2 | Deux onglets | même jeton deux fois | 200 et 200 | `TokenIssuerIT.replace_twiceTheSameToken_replacesItOnlyOnce` | ✅ | ✅ main |
| 2b | Nouveau jeton non enregistré | erreur en base | l'ancien reste valable | `TokenIssuerIT.replace_nextTokenNotSaved_leavesTheOldOneUsable` | ✅ | — |
| 3 | Dépense renvoyée après purge | même clé | une seule dépense | `ExpenseIT.recordExpense_sentAgainOnceTheKeyIsPurged_returnsTheFirstOne` | ✅ | ✅ main |
| 3b | Décaissement renvoyé | même clé | un seul | `WithdrawalIT.recordWithdrawal_sentAgainOnceTheKeyIsPurged_returnsTheFirstOne` | ✅ | ✅ main |
| 3c | Réception renvoyée | même clé | une seule, stock compté une fois | `SupplierReceiptIT.receive_sentAgainOnceTheKeyIsPurged_returnsTheFirstOneAndReceivesOnce` | ✅ | ✅ main |
| 3d | Prestation renvoyée | même clé | une seule | `ServiceRecordIT.recordService_sentAgainOnceTheKeyIsPurged_returnsTheFirstOneAndConsumesOnce` | ✅ | ✅ main |
| 4 | Historique du livreur | saisie 8 h, livrée 15 h | 15 h | `driver-history-page.spec.ts` | ✅ | — |
| 5 | Commande de la veille | à préparer | « En retard » et date | `DayLiveIT.getLive_orderOfYesterdayStillToDeliver_isShownAsLateInTheFeed` | ✅ | ✅ main |
| 5b | Journée chargée | plus de 30 opérations et un retard | le retard reste visible | `DayLiveServiceImplTest.getLive_busyDayWithALateOrder_keepsThePlaceOfTheLateOrder` | ✅ | — |
| 6 | Export refusé | 422, 409, panne | raison du serveur, ou message générique | `error-interceptor.spec.ts`, `export-service.spec.ts` | ✅ | — |

## Résultat de l'exécution

- 29/12/2026, à la main : application réelle et PostgreSQL 16 sur une base de démonstration : clés purgées en base, puis même requête
  renvoyée. Suivi du jour contrôlé à 390 px.
- Tests automatiques : passés en CI le 29/12/2026 (PR #385).

## Anomalies

- Aucune.
