# Scénario de test — VTE-12 · Avoirs du jour comptés partout et vente jamais doublée

Statut : tests automatiques écrits, ☐ à lancer en CI · Vérifié à la main le 24/12/2026 · [description](description.md) · [guide](guide.md)

## Pré-requis

- Migration `2026_12_24-60-changelog.sql` ; un administrateur, deux vendeuses, un livreur ; deux journées, J et J+1.
- Statuts : ☐ = test automatique non exécuté ; ✅ main = passé à la main sur l'application (voir « Résultat »).

## Avoirs du jour

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Vente de J remboursée à J+1 | 138 100,73 vendus, 96 387,15 rendus | rendus à part, net 41 713,58 | `SaleDaySummaryServiceImplTest.getSummary_creditNoteOnAnEarlierSale_keepsWhatCameBackApartAndTakesItOffTheNet`, `SaleQueryIT.getDaySummary_earlierSaleCreditedToday_isGivenApartAndTakenOffTheNet` | ☐ | ✅ main |
| 1b | Mêmes chiffres partout | J et J+1 | net = tableau de bord = canaux = livre des ventes = caisse de clôture | — (à la main) | — | ✅ main |
| 1c | Vente remboursée le jour même | 1 crème | ni vendue ni rendue | `SaleQueryIT` (vente annulée) | ☐ | ✅ main |
| 1d | Plus de rendus que de ventes | 25 500 vendus, 32 500,50 rendus | net −7 000,50 | `SaleDaySummaryServiceImplTest` (cas 1) | ☐ | — |
| 1e | Filtres | autre canal, autre vendeuse | aucun rendu, net 0 | `SaleQueryIT` (cas 1) | ☐ | ✅ main |
| 1f | Clôture PDF | 2 huiles et 1,486 kg d'argile rendus | partie « Articles rendus, vendus un autre jour », net égal à celui de l'en-tête | `ClosingFileWriterTest.pdf_earlierSaleCreditedThatDay_printsTheReturnsApartWithTheNet` | ☐ | ✅ main |
| 1g | Clôture Excel | avec, puis sans retour | feuille « Articles rendus » seulement s'il y en a | `ClosingFileWriterTest.xlsx_returnsOnlyHaveASheetWhenThereAreSome`, `DayClosingExportIT` | ☐ | ✅ main |
| 1h | Clôture sans retour | jour J | aucune mention de retour | `ClosingFileWriterTest.pdf_nothingGivenBack_doesNotMentionReturns` | ☐ | ✅ main |
| 1i | Page Ventes | 42 500, −24 000, −12 500 | deux blocs, net 6 000 | `sales-page.spec.ts` « montre à part ce qui est revenu d'un autre jour… » | ☐ | ✅ main |

## Vente jamais doublée

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 2 | Renvoi 24 h 05 après | J+1, journée pas encore ouverte | 201, première vente, stock inchangé | `SaleServiceImplTest.createSale_requestKeyAlreadyRecorded_returnsTheFirstSaleWithoutSellingAgain` | ☐ | ✅ main |
| 2b | Réponse mémorisée effacée | même clé | 201, première vente | `SaleIT.createSale_sentAgainOnceTheKeyIsPurged_returnsTheFirstSaleAndSellsNothing` | ☐ | ✅ main |
| 2c | Renvoi 200 jours après | même clé | 201, première vente | — (à la main) | — | ✅ main |
| 2d | Première vente avec une clé | clé neuve | la clé est gardée avec la vente | `SaleServiceImplTest.createSale_newRequestKey_isKeptWithTheSale` | ☐ | — |
| 2e | Sans clé | même contenu | une vente de plus | `SaleIT` (ventes existantes) | ☐ | ✅ main |
| 3 | Autres écritures en file | dépense renvoyée 24 h 05 après | la même dépense | `IdempotencyStoreIT.claim_answeredKeys_areKept180Days` | ☐ | ✅ main |
| 3b | Requête jamais terminée | 25 h, puis 23 h | libérée, puis encore réservée | `IdempotencyStoreIT.claim_keysNeverAnswered_areFreedAfter24Hours` | ☐ | — |
| 3c | Avoir renvoyé | même facture | 409, un seul avoir | `CreditNoteIT` | ☐ | ✅ main |

## Quantités et montants

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 4 | Quantité à 3 décimales | 1,486 kg | « 1,486 » sur la facture et la clôture | `PdfExporterTest.export_quantityWithoutFormat_keepsThreeDecimals` | ☐ | ✅ main |
| 4b | Total d'articles de la clôture | 7,205 | virgule, pas de point | `ClosingFileWriterTest` (cas 1f) | ☐ | ✅ main |
| 5 | Montant trop grand | 999 999 999 × 99 999 999 999,99 | 422, rien d'enregistré | `SaleIT.createSale_amountTooLargeForTheColumns_returns422AndRecordsNothing`, `SaleTest.record_lineTotalOrSubtotalAboveTheLargestAmount_throwsBusinessException` | ☐ | ✅ main |
| 5b | Coût d'achat trop grand | même calcul sur le coût | 422 | `SaleTest.record_purchaseCostAboveTheLargestAmount_throwsBusinessException` | ☐ | — |
| 5c | Borne | 999 999 999 999,99 | accepté | `SaleTest.record_exactlyTheLargestAmount_isAccepted` | ☐ | — |

## Sécurité

| # | Cas | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|
| 6 | Résumé du jour sans jeton, puis livreur | 401, 403 | `SaleQueryIT.getDaySummary_withoutTokenOrAsDeliveryDriver…` | ☐ | ✅ main |

## Recette manuelle

| # | Étape | Attendu | Statut |
|---|---|---|---|
| R1 | Rembourser une vente de la veille, ouvrir Ventes | bloc « Articles rendus », net égal au tableau de bord | 🧪 |
| R2 | Clôturer, télécharger le PDF et l'Excel | mêmes rendus, même net | 🧪 |
| R3 | Vendre sans réseau, éteindre le poste deux jours, le rallumer | une seule vente | 🧪 |

## Résultat de l'exécution

- 24/12/2026, à la main : application réelle et PostgreSQL 16 sur une base jetable, horloge avancée ; 74 contrôles sur
  74 par l'API, page Ventes relue à 1366 px et 390 px.
- Tests automatiques : compilés, **non exécutés** ; à lancer en CI.

## Anomalies

- Aucune.
