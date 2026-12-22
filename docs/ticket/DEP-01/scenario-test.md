# Scénario de test — DEP-01 · Dépenses internes

Statut : tests automatiques écrits, ☐ à lancer en CI · Vérifié à la main le 22/12/2026 · [description](description.md) · [guide](guide.md)

## Pré-requis

- Migration `2026_12_22-60-changelog.sql` ; journée du jour ouverte ; un administrateur, une vendeuse, un livreur.
- Statuts : ☐ = test automatique non exécuté ; ✅ main = passé à la main sur l'application (voir « Résultat »).

## Scénarios issus des critères

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | La vendeuse enregistre | `15000`, repas, espèces, Boutique, `" déjeuner "` | 201, `DEP-0001`, date du jour, motif nettoyé | `ExpenseIT.recordExpense_seller_ignoresTheServerFieldsAndTracesIt` | ☐ | ✅ main |
| 1b | Montant tapé avec espace et virgule | `12 500,5` | 12500,5 envoyé une seule fois malgré un double clic | `expense-form.spec.ts` « envoie une seule fois une saisie nettoyée… » | ☐ | ✅ main |
| 1c | Formulaire vide | montant `0`, motif `"   "` | rien n'est envoyé, 2 messages | `expense-form.spec.ts` « n'envoie rien sans montant ni motif… » | ☐ | ✅ main |
| 1d | Hors ligne | requête rejouée avec la même clé | une seule dépense | `expense-service.spec.ts` « enregistre une dépense par la file hors ligne » | ☐ | ✅ main (rejeu serveur) |
| 2 | Espèces déduites | 15 000 Ar à la Boutique | attendu Boutique −15 000, Livraison inchangée | `ExpenseIT.closingCash_cashExpense_isTakenOffItsOwnTillOnly` | ☐ | ✅ main |
| 2b | MVola | 7 000 Ar | caisse inchangée | idem | ☐ | ✅ main |
| 2c | Verrouillage | 200 000 vendus, 25 000 dépensés | attendu figé 175 000, dépenses nommées au journal | `ClosingCashFreezerTest.freeze_cashExpenses_areFrozenAndNamedInTheJournal` | ☐ | ✅ main |
| 2d | Saisies pendant le verrouillage | 8 verrouillages, 48 saisies à chaque fois | montant figé = somme réelle, les suivantes en 409 | — (à la main, écart en « Anomalies ») | — | ✅ main |
| 3 | Annulation | motif `doublon` | statut annulé, espèces rendues à la caisse | `ExpenseIT.cancelExpense_administrator_givesTheCashBackOnce` | ☐ | ✅ main |
| 3b | Deux annulations | 6 en même temps | une 200, les autres 409 | `ExpenseTest.cancel_twice_throwsConflictExceptionAndKeepsTheFirstReason` | ☐ | ✅ main |
| 3c | Bouton « Annuler » | vendeuse / administrateur | absent / présent sur les dépenses valables | `expenses-page.spec.ts` | ☐ | ✅ main |
| 4 | Totaux | 15 000 espèces, 7 000 MVola, 999 annulée | total 22 000, espèces 15 000, 2 dépenses | `ExpenseIT.getExpenses_filtersAndSummary_leaveTheCancelledOnesOutOfTheTotals` | ☐ | ✅ main |
| 4b | Par catégorie | transport 18 000, repas 15 000 | la plus élevée d'abord | `ExpenseServiceImplTest.getSummary_severalMethods_groupsByCategoryTheHighestFirst` | ☐ | ✅ main |
| 4c | Export | période du jour | fichier PDF ; somme Excel = total affiché | `ExpenseIT.exportExpenses_seller_downloadsThePdf` | ☐ | ✅ main |

## Sécurité et erreurs

| Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|
| Sans jeton | lecture, totaux, export, saisie | 401 | `ExpenseIT.expenses_withoutToken_return401` | ☐ | ✅ main |
| Livreur | idem | 403, menu absent | `ExpenseIT.expenses_deliveryDriver_return403` | ☐ | ✅ main |
| La vendeuse annule | — | 403 | `ExpenseIT.cancelExpense_administrator_givesTheCashBackOnce` | ☐ | ✅ main |
| Champs imposés par le client | `id`, `number`, `status`, `businessDate` | ignorés | `ExpenseIT.recordExpense_seller_ignoresTheServerFieldsAndTracesIt` | ☐ | ✅ main |
| Données refusées | `0`, `-1`, `10.005`, `10000000000000`, entrepôt, motif vide ou de 201 caractères | 422 | `ExpenseIT.recordExpense_invalidData_returns422` | ☐ | ✅ main |
| Paiement à la livraison | `ON_DELIVERY` | 400 | `ExpenseIT.recordExpense_paymentOnDelivery_returns400` | ☐ | ✅ main |
| Journée clôturée | saisie, annulation | 409 | `ExpenseIT.recordExpense_dayClosed_returns409`, `ExpenseIT.cancelExpense_dayClosed_returns409` | ☐ | ✅ main |
| Dépense inconnue | identifiant au hasard | 404 | `ExpenseIT.cancelExpense_unknown_returns404` | ☐ | ✅ main |
| Période | 366 jours / 367 jours / à l'envers | 200 / 422 / 422 | `ExpenseServiceImplTest.getSummary_periodBounds_accepts366DaysAndRejects367`, `ExpenseIT.getExpenses_invalidPeriodOrSize_isRefused` | ☐ | ✅ main |

## Recette manuelle

| # | Étape | Attendu | Statut |
|---|---|---|---|
| R1 | Vendeuse : Dépenses → 5 000 Ar, repas, espèces, Boutique | message vert, ligne en haut de la liste | 🧪 |
| R2 | Clôture | « Dépenses en espèces déduites −5 000 Ar », espèces attendues baissées d'autant | 🧪 |
| R3 | Administrateur : annuler la dépense avec un motif | ligne barrée « Annulée », la caisse remonte | 🧪 |
| R4 | Exporter en PDF et en Excel | total identique à l'écran | 🧪 |

## Résultat de l'exécution

- 22/12/2026, à la main : application réelle et PostgreSQL 16 sur une base v1.0.1 migrée ; API, écran PC (1366 px) et
  téléphone (390 px). Retour arrière de la migration rejoué sur une copie de la base.
- Tests automatiques : compilés, **non exécutés** ; à lancer en CI.

## Anomalies

- Mineur : pas de test automatique pour les saisies simultanées au verrouillage (2d), vérifié à la main seulement.
